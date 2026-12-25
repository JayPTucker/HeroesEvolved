# Meltdown hazards and protective suits: notes for agents

The meltdown field, friction burns, radiation deaths, the suits and the HUD gauges (`radiation/MeltdownField`, `speed/SpeedFriction`, `hazard/`, `HazardArt`, `gui/HudGauges`). Read the armor skill ([SKILL.md](../../.claude/skills/minecraft-armor/SKILL.md)) before changing anything worn. What the player sees: [protective-suits.md](../protective-suits.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Reusable patterns from meltdown hazards and the protective suits

Meltdowns became dangerous to stand near and a speedster's top speeds dangerous to run at, with two suits to keep it off
(November 2026: `radiation/MeltdownField`, `radiation/RadiationDeaths`, `speed/SpeedFriction`, `hazard/`, art in
`client/effects/setpiece/HazardArt`, the peeling skin in `client/BurnClient`). What the player sees is in
[docs/protective-suits.md](../../docs/protective-suits.md).

- **One field for anything melting down.** `MeltdownField.tick(core, progress, held)` is called every tick by whatever is
  melting down (RadiationService's detonation loop, `VillagerMeltdown.tick`): shock waves, the lethal near-field and the
  decaying ground all scale from `progress`. A core that stops being ticked ends itself after five ticks. A new thing
  that melts down (a boss, a reactor block) is one call, not a copy.
- **A hazard is nobody's blow.** Meltdown heat and friction are their own damage types (`hazard/HazardDamage`) with no
  attacker when a player is the source, so PvP rules don't stop a co-op meltdown from killing friends (vanilla only
  gates damage whose causing entity is a player). A villager's meltdown names him, for the death message.
- **Suits are a question, not armor points.** `Suits.radiation(entity)` (a quarter a piece of either suit),
  `sealed`, `friction`, `frictionProof` and `meltdownProof` are the one place that decides protection; the damage code
  multiplies by `1 - shield` and calls `Suits.wear`. Ordinary armor is bypassed by the damage types' tags. A new hazard
  suit (a fire suit, a vacuum suit) is another `Suits.Kind`.
- **The solar flare's heat asks the same question** (December 2026, `flare/SolarFlare.step`): its gauge rises only
  under open sky by day (`canSeeSky`, out of water), `Suits.radiation` keeps it off and wears the suit, and past full it
  hurts with `HazardDamage.SOLAR_FLARE` (bypasses armour, no knockback) and `BodyBurn.raise`. Its ring is
  `HudGauges.flare` beside the others. Players: [solar-flare.md](../solar-flare.md).
- **Survive, don't dodge.** Regeneration's "can't die of it" is a `LivingDamageEvent.Pre` clamp to health − 1 on the
  meltdown type (`MeltdownField.regrow`), so the hit still lands, burns and doses.
- **Radiation sickness reads suits too.** `RadiationSickness.immune` is true for a sealed wearer, so every dose anywhere
  respects the suits with no per-call change.
- **Telling deaths apart after the fact.** `RadiationDeaths.mark(entity)` records "radiation just hurt this"; the death
  hook counts a death as radiation if it was marked in the last half-second, sick, or hit by a radiation damage type.
  Mark wherever radiation hurts (the blast's wave and fallout, the sickness, the field) and every such death burns away.
- **Hiding a corpse while it breaks apart.** `RAD_DISINTEGRATE` is bound to the dying entity; `HazardArt.disintegrating`
  keeps it hidden while the piece plays *and for as long as it stays dead* (a dead player lies there until they respawn),
  and `BurnClient.hide` cancels `RenderLivingEvent.Pre` for it. The piece carries the body's height in its scale and its
  width in the target's distance, so any creature breaks into cubes of its own size (humanoids use body parts).
- **Repainting a player's own skin.** `BurnClient` reads a skin back from the GPU once (`NativeImage.downloadTexture`
  after binding it, sized with `GL_TEXTURE_WIDTH`), repaints a `DynamicTexture` copy in 24 steps of blotchy value noise
  (burnt pixels clear, a glowing then charred edge), and `mixin/BurnSkinMixin` returns it from
  `PlayerRenderer.getTextureLocation`. The player's translucent skin shader discards the cleared pixels. Use this for any
  effect that changes the skin itself (frost creeping, stone spreading).
- **A state sent only as it changes must be forgotten when the body is out of sight (December 2026).** `BodyBurn`
  sends a burn to whoever tracks the player as it changes, and `BurnClient` kept it by entity id for good. A viewer who
  lost sight of a burnt player (distance, another world, a respawn) never heard them heal, and saw them burnt from then
  on (Trello: "skin changed due to nuclear radiation (burnt) does not heal back properly"). `BurnClient` now forgets a
  body on the client's `EntityLeaveLevelEvent` and every body when the client's world changes; `BodyBurn.tracking`
  tells a viewer the burn again when they see the body anew, and `BodyBurn.dimension` tells the player their own after
  a change of world. Any per-entity look kept on the client from a payload (not synced entity data) needs the same.
  Tests: `BodyBurnGameTests`; the end of `SuitPreview` checks a departed body is forgotten, the player's burn survives
  a trip to the Nether and back, and the skin grows back whole.
- **Something under the skin.** `BurnClient.EmberLayer` draws the player's own model parts again, thinner
  (`ModelPart.xScale`/`zScale` 0.9, `yScale` 0.97, restored after), with its own texture and an `eyes` glow pass. Where
  the skin is whole it hides the layer by depth; where it is clear the layer shows.
- **A dyeable armor with an undyed overlay.** `ArmorMaterial.Layer(id, "", true)` plus `Layer(id, "_overlay", false)`,
  a default `DYED_COLOR` component on the items, the `minecraft:dyeable` item tag, and an item color handler on layer 0.
  The velocity suit's red is the dye; its white ceramic plates and charcoal under-suit are the overlay, so a recoloured
  suit keeps both, and the V cut through the chest plate's overlay shows the dye. The overlay must be clear wherever
  the dye should show, on every face, or that face never takes the dye.
- **3D armor: read `.claude/skills/minecraft-armor/SKILL.md`** before making anything worn. Details (fins, plates,
  belts, bands, tanks, soles) are extra boxes added as children of the body parts in the suit's own model, textured from
  the armor texture's freed hat area.
- **Armor worn close.** Vanilla armor inflates its boxes by a whole pixel (half for leggings), far too bulky for a
  suit. `client/SuitModels` registers an outer and an inner layer definition per suit, each built from
  `HumanoidArmorModel.createBodyLayer` with every part replaced at its own `CubeDeformation` (`mesh(head, body, arms,
  legs)`), bakes them lazily, and returns them from an `IClientItemExtensions` (`RegisterClientExtensionsEvent`);
  NeoForge copies the poses over. Keep each layer just past the player's own outer skin layer (hat 0.5, jacket, sleeves
  and pants 0.25), or skin pixels poke through, and the outer pieces just past the leggings. A skin-tight suit sits at
  0.36 to 0.55; hazmat cloth hangs looser (0.5 to 0.7). A band that wraps a part takes a three-axis deformation
  (`new CubeDeformation(x, y, z)`) so it is thick round the limb but not tall.
- **The suits' redesign (5 December 2026)** followed Rime and Bedrock Mail's lessons (conjuring.md, "Armour reads as
  armour through plates, contrast and silhouette"): 128x64 textures with vanilla's layout in the corner, painted box by
  box, separate pieces with a lit top and a shadowed foot over a dark under-layer, details that break the outline (the
  hood's cartridges and tank, the cowl's fins), one emblem each. What the rounds of photographs taught:
  - **The generator repeats every box, and checks it.** `RAD_OUTER`, `RAD_INNER`, `VEL_OUTER` and `VEL_INNER` in
    `generate-suit-textures.py` list each box of `SuitModels` by name, offset and size; `check_layout` reads the Java
    (a balanced-bracket scan, since arguments like `armX(side)` hold brackets) and stops if a box is missing, sized
    differently or overlaps another's texture. Change both together.
  - **A flat emblem a few pixels wide reads as a face.** Every 7-pixel trefoil, drawn or computed, looked like a creeper
    or a smiling bear: three dark blobs round a dot are eyes and a mouth. The trefoil is built in 3D instead: three
    black blades, each a narrow inner box and a wide outer box (a wedge), turned to 30, 150 and 270 degrees about the
    label's centre, with a z deformation of -0.35 so they stand barely off it. The 16x16 coat icon shows hazard
    stripes (two-pixel diagonal bands), not a trefoil, for the same reason; the velocity suit icon's V first showed as
    two dots over a bar, a smile, until the plate was widened so the V's arms run unbroken through white. Check icons
    scaled up beside each other (a contact sheet), not only in the inventory.
  - **Side faces are darkened by the entity light,** so a white detail on a side (the cowl's fins, a stripe) must be
    painted brighter than the same white on the front, or it reads grey.
  - **Fins that rise past the crown read as horns from behind.** The velocity fins sit low at the temples, rise little
    and flare outward.
  - **Bulk and clutter:** shoulder caps and forearm guards first drawn at 0.9 read as pauldrons; 0.62 and 0.58 read as
    suit plates. Two vents read as a wall socket; three slits read as a grille.
  - **Photograph close.** `SuitPreview`'s close-ups (front, back, side, head, low quarter for each suit; four dyes;
    pieces alone and mixed) are what showed every problem above. `-PsuitsOnly` on the preview stops after them for quick
    rounds.
- **All our armour is made at the Suit Fabricator, and only there.** A new armour piece is a line in `SuitPatterns.suits()`
  (its set's tab, the base it is laid over, its materials by item or tag), never a crafting or smithing recipe:
  `MachineGameTests.everyPieceOfArmorIsMadeInTheFabricatorAndNowhereElse` fails for any armour of ours that has none, or that a
  recipe also makes. The picked pattern lives in `SuitFabricatorBlockEntity`, so hoppers and redstone can work it. The Eclipse,
  velocity and radiation suits cost `MachinePower.FABRICATOR` (RF and Corona); everything else is `MachinePower.PRESS` (RF alone),
  because ore armour has to be within reach before the first Eclipse.
- **A lining is a data component** (`ModItems.LEAD_LINED`), asked in one place, `Suits.shields`; its 3% weight is added by
  `ItemAttributeModifierEvent`, so it works on any mod's armour and nothing about the item is copied.
- **`List.of(...).contains(null)` throws.** `SuitPatterns.suit(null)` crashed the client the first time anyone opened an untouched
  Fabricator; every game test picked a piece first, and only the photographs found it. Open a new screen with nothing in it.
- **Pin what's left behind.** A runner who burns away keeps the ring's middle from the moment they broke
  (`SpeedContainment.Run.pinned`), so if the target is carried off or blows up, the burning body stays put. Anything
  that plays out over a target that can move should decide whether it follows or stays, and store the point if it stays.
- **A setting you scroll while a move runs.** The Cyclone's speed (`SpeedKit.cycloneSpeed`) is changed by a
  `CycloneSpeedInputPayload` from `client/ClientCyclone`, whose scroll handler runs at HIGH priority and only while the
  server's `CycloneStatusPayload` says a Cyclone is running, so it never fights the run-speed or flight scroll. The
  status payload also feeds the HUD ring. The move reads the setting each tick (vacuum up to 2, wind and the tornado
  from 3), so a change takes effect at once.
- **Compact HUD rings.** `gui/HudGauges` draws a row of small ring gauges (Momentum with run-speed pips, Overrun, heat,
  skin) as quads in `RenderType.gui()` (`arc`: a ring segment clockwise from the top), with the value in the middle at
  half or three-quarter scale and a tiny label or setting pips under it. Every power's readout is one (radiation Core,
  Resonance in a rainbow, Strain, Geokinesis's Root (and Breath while tunnelling), Regrowth and the downed timer, Flight, Momentum and
  Overrun, heat and skin): each adds `HudGauges.Gauge.ring(...)` (or `dial`) to one list, and `HudGauges.row` draws
  them, each ring given room for its label (`HudGauges.layout`, so OVERCHARGED never runs into its neighbour), wrapping
  into rows at the screen's edge. Words remain only for an instruction you need right now (giving up when down,
  steering a flight maneuver). A power's ring shows for whoever can use its resource, asked of
  `ClientPowerState.holds(PowerResources.Resource.X)`, the same rule the server keeps the resource by (an empath's
  copies included; [powers/mimicry.md](powers/mimicry.md), "Resource rings"), never a check of the player's own power.
  Matter Assembly's Matter has a ring too (`AbilitySlotHudOverlay.matter`). Each ring
  only appears while it has something to say. Prefer a ring to another line of text and a bar when adding a readout.
  A ring can show what was just spent (`Gauge.ghost(to, colour)`, a pale arc past the fill that the caller shrinks),
  shake (`nudge(dx)`) and draw more over itself where the row put it (`decorate`, a burst or sparks); a power's
  reserve ring (`client/SoarClient`, Electrokinesis's rungs and Vibe's bands among them) draws itself this way. Every power's ring belongs in this row, never beside the stamina bar.
  `uitest/HudGaugePreview` (flag `heroes.preview.gauges`) photographs every state with the readings set on the client. A value the server sends in small steps (the burn healing) looks still on the
  client, so "regrowing" is remembered for a moment after each step down (`BurnClient.regrowing`).
- **Friction from real movement.** `SpeedFriction` measures a runner's own displacement each tick (smoothed, ignoring
  jumps over 8 blocks so Blitz and teleports don't count) instead of reading run settings, so Momentum and any future
  speed source count the same. Fire would be smothered by the speedster's own running (`SpeedService.smother`), so
  friction burns with its damage type and particles rather than setting them alight.
- **Village counts that don't shrink.** A meltdown's village is gathered again every two seconds (near the bell, a
  home/job/meeting memory near it, or in the blast's reach), never shrinks, is saved with him, and the end count treats
  an unloaded villager as alive unless the death hook saw them die. Check `brain.hasMemoryValue` before `getMemory`.
- **A safe point outside a village.** `VillagerMeltdown.safePoint` reads the village's POIs (`PoiTypeTags.VILLAGE`) for
  its extent, then searches rings outward from just past it for open natural ground clear of every building and of the
  blast. Use it for any "meet here" marker that must not land on a roof.
- **The Eclipse armour (Trello #247, December 2026)** is armour above netherite, not a hazard suit, but it is made at the
  Fabricator and built by the armor skill, so it lives here too. Players: [protective-suits.md](../protective-suits.md),
  "The Eclipse armour".
  - **A pattern laid over a piece keeps the piece.** `SuitPatterns.Need.base` marks the netherite piece; `Pattern.make(input)`
    is `transmuteCopy` of it (enchantments, name, wear), minus the trim, which vanilla draws in the 64x32 layout and
    would land wrong on a 128x64 model. `make()` with no input stays the plain piece for buttons and JEI.
  - **Its Totality** (`helix/Totality`, key U, `TotalityPayload`): server state only, by `ServerPlayer`, never on the item. The
    drawing (`TotalityArt`, `Radiance.dusk`) is a piece bound to the wearer and told again every 2 seconds; `SetPieceClient.add`
    swaps the old one for it with its age kept, so it never falls twice, and `SetPieceClient.on(piece, entity)` is how the HUD
    knows. The dusk is measured as a ball from the feet, as the server measures it, so its rim is where powers come back.
    The black face on the ring is a plain `Canvas.disc`: `Radiance.eclipse` fades within half a block of what is behind it, so
    laid on somebody's back it wasn't there at all.
  - **A Ringfire Core makes it another thing on the same key** (`Totality.ring`): one `Held` with a flag, never a second map or a second key.
    `by(entity)` skips a ring, so it quiets nobody; it lights friends through `events/Ringlight.light`, the same one call the ring in the sky makes. Its first
    plan (a core that fills itself in the sun) was dropped, because the Dayglass Core already does that.
  - **The most armor the game counts is 30, and toughness 20** (the attributes' own limits): past that a number on an item is a
    lie. The set is exactly 30.
  - **The resource is the seams.** The charge lives on each piece (`HelixItems.CORONA`, the cells' component; absent
    means dormant), so it travels with the piece and every viewer's game already has it through vanilla's equipment
    sync. `EclipseArmourModels.SeamLayer` draws the same model again, full bright and added on top, with a seams-only
    twin texture (`eclipse_seams_layer_N.png`, written beside the base by the generator), RGB scaled by how full the
    piece is: the base paints the seams dark, so a dormant piece shows dark seams and a charged one lights them. The
    layer is added to player and armour-stand renderers, the two that charge.
  - **A glow over armour needs the armour's layering.** Vanilla draws armour pulled a hair toward the camera
    (`VIEW_OFFSET_Z_LAYERING`, as the glint does), so plain `RenderType.eyes` over the same model sat just behind it,
    failed the depth test and never showed, though the layer ran every frame (the first photographs were all dark).
    `EclipseArmourModels.Seams` is vanilla eyes plus that layering and no culling; copy it for any lit layer on armour.
    The suit preview checks the glow really draws (`seamsDrawn`) and photographs it lit.
  - **Dark seams are lines, not bands.** The first texture shaded every plate with a bright top row and a near-black
    foot and rang each arm with five seams: the set read as a striped barrel, a 2x2 seam under the visor read as a
    mouth and a lit dot on each knee as eyes. Now plates are shaded softly, the under-layer shows only at the flanks,
    inner elbow and behind the knee, and each limb has at most two seams.
  - **One question for the charge:** `helix/EclipseArmour` (charge, capacity, `fill` in head-to-foot order up to a
    share, `drain` from the fullest piece, `soaks`). The totality hook is one call in `EclipseCharging.tick`, the
    lightning hook one call in `ElectroService.energize` (every place lightning works a machine), the cell is
    `CoronaCellItem.use`. A new way to charge it is another caller of `fill`.
  - **Its gifts ask the shared questions.** More stamina is a factor in `PlayerEnergyService.getMaximumEnergy`
    (`EclipseArmour.stamina`); stronger powers is `EclipseArmour.strength` on `LivingIncomingDamageEvent`, counting a
    hit as a power's unless `BossLocks.plain` calls it a plain weapon (the same test the bosses' locks use), and only
    for a gifted player. Both scale with `EclipseArmour.share`: the charged pieces' share of the set, zero unless the
    chestplate (which takes the Nether Star at the Fabricator) is charged, so the star can't be skipped.
  - **Soak after armour, in `LivingDamageEvent.Pre` at LOW.** The blow still lands (knockback, the hurt flash); only
    health is spared. Hazards a suit answers are excluded so the armour never makes the radiation and velocity suits
    pointless.
  - **A generator can borrow another's helpers.** `generate-eclipse-armour-textures.py` loads `generate-suit-textures.py`
    with `importlib` and points its `SUITS_JAVA` at `EclipseArmourModels.java`, so `check_layout` checks the new model
    with no copy of the code.
- **Textures:** `py -3 tools/generate-suit-textures.py` draws the lead ore, leaded glass, both suits as worn (128x64) and the ember body;
  the bench, the materials and the suits' icons are in [item-art.md](item-art.md).

- **Overexertion is a bound face effect, not a spray of blood.** `OverexertionArt` follows the living eye and view
  direction in the SOFT pass, with a small nose streak, sparse drops and eased ends; it hides in the owner's first
  person. The private HUD uses fading vignette bands in `EnergyHudOverlay`, and its packet enqueues client work.
