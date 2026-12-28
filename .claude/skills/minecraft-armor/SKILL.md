---
name: minecraft-armor
description: Design and build wearable 3D armor, suits, costumes, helmets and other worn gear for the Heroes Evolved mod - skin-tight suits, raised emblems, fins, belts, cuffs, tanks, soles, anything that should stand off the body in 3D - with its own armor model, a texture generator and in-game photographs. Use this whenever the task involves making or changing anything a player or mob wears (a new suit, armor set, helmet, mask, cape-like piece or costume), when worn gear looks too thick, too flat or too bulky, or when the user shares a picture of armor they want something like.
---

# Wearable 3D armor for Heroes Evolved

Vanilla armor is a set of boxes one pixel bigger than the body, painted. That is right for plate
armor and wrong for almost everything a hero wears. A suit should hug the body, and its details
(a chest plate, fins, a belt, cuffs, a tank) should stand off it in real 3D. This skill does both
with plain NeoForge: a custom `HumanoidArmorModel` per look, extra boxes as children of the body
parts, and a texture drawn by a script. The reference implementations, both rebuilt on 5 December 2026 to the rules
below, are `client/SuitModels` (the radiation and velocity suits) with `tools/generate-suit-textures.py`, and
`client/conjure/ConjuredArmorLayer` (Rime and Bedrock Mail, armour drawn over the player by a layer) with
`tools/generate-conjured-armor-textures.py`; read the pair closest to your task first.

Related notes: how the suits protect (`Suits`, one question for every hazard), the Suit Fabricator, dyeable layers,
the burnt-skin repaint and what each round of the suits' photographs taught are in
[docs/agents/hazards-and-suits.md](../../../docs/agents/hazards-and-suits.md); the conjured armours' lessons are in
[docs/agents/conjuring.md](../../../docs/agents/conjuring.md), "Reusable patterns"; preview rules are in
[docs/agents/previews.md](../../../docs/agents/previews.md). What the player sees of the suits:
[docs/protective-suits.md](../../../docs/protective-suits.md).

## Is it armor at all?

- **Armor** is an item in an armor slot that anyone (a player, an armor stand, a mob) can wear and take off. This skill.
- **A character's look** (Sylar, the Company's agents, story actors) is a skin drawn by a generator:
  `tools/GenerateCompanyTextures.java`,
  `tools/generate-companion-skins.py` (Claire, Peter, Lily, Theresa, Guynorman, and Sylar for both the story and the boss: **the one to copy**, six tones to a colour, folds, and hair and
  collars that stand off the body), `tools/generate-townspeople.py` (the crowd's forty-eight, the police, Noonday's guards and survey men, the
  Director: the same brushes put together as garments, so a new passer-by or uniform is a line of its table, or a function of `sweater`,
  `blazer`, `trousers`, `long`, `face`), `tools/GenerateStoryActorTextures.java` (Noah and Ted, the older flat drawing). Two things its first
  sheet got wrong: **creases as single dark pixels read as dirt or camouflage at a distance**, so they go in pairs along a line, a light pixel
  beside them, and hang straighter on pressed trousers than on jeans (`HANG`, `PLAIN`); and **a cloth's neighbouring tones must stay close**
  (about a sixth apart, `dyed`), or every fold is a hole. Change the generator, never the PNG. A boss's costume belongs here, not in
  an armor model (see the bosses skill, [../minecraft-bosses/SKILL.md](../minecraft-bosses/SKILL.md)).
- **A prop on the face or head** (glasses, a headset, a hat) is an item with a 3D model drawn by the head item layer,
  `Equipable` in the head slot: `item/HornRimmedGlassesItem` is the pattern. Painting it into an 8-pixel face reads as
  a mask ([docs/agents/story-and-scenes.md](../../../docs/agents/story-and-scenes.md), "Props on a face are items").
- **A change to the skin itself** (burning, frost creeping, stone spreading) repaints a copy of the player's skin
  (`client/BurnClient`, [hazards-and-suits.md](../../../docs/agents/hazards-and-suits.md)).

## 1. Design before code

**Armour reads through plates, contrast and silhouette, not noise.** One noisy texture on vanilla's boxes reads as a
coloured skin, however detailed. Every good reference shares four things; plan each one before any code:

1. **Separate pieces.** Plates, panels, straps and cuffs, each with a lit top edge and a shadowed foot, so the eye sees
   where one ends and the next begins.
2. **A dark layer between them** (mail, an under-suit, rubber), showing at the sides, joints and seams. It is what makes
   the pieces read as pieces.
3. **A silhouette that breaks the body's outline** from the front and from behind (the third-person camera sees the
   back most): fins, cartridges, a tank, pauldrons, a crest. A plain box outline is a skin.
4. **One emblem**, raised or cut through a plate. Two compete; none leaves the chest empty.

Then write down, for each piece (head, chest, legs, feet):

- **What is close-fitting** (painted on the thin base boxes) and **what stands off** (extra boxes).
  Pick four to eight 3D details for the whole set; more reads as clutter at Minecraft's scale.
  Good ones: a raised emblem plate, fins or ear pieces, a belt, wrist or forearm bands, boot
  cuffs, toe caps or thick soles, a respirator, a back tank, shoulder caps.
- **Colours**: a base, a trim and the dark under-layer. Keep any glow to a few thin seams. If the base should be
  dyeable, the trim and the under-layer go in an undyed overlay (see 4).
- **Originality**: take inspiration, never copy a real character's emblem or exact costume.
  Change the emblem's shape, the trim colour and the arrangement of details. Say what you
  changed and why when you show the result.

## 2. The thin base

Inflate each box (`CubeDeformation`, in model pixels) only just past the player's own outer skin
layer, so no skin pixel pokes through, and keep outer pieces over the leggings:

| Layer | Vanilla | Skin-tight (velocity) | Hanging cloth (radiation) | Must clear |
| --- | --- | --- | --- | --- |
| head (helmet) | 1.0 | 0.55 | 0.7 | the hat layer, 0.5 |
| body (outer) | 1.0 | 0.42 | 0.62 | the jacket, 0.25, and the leggings |
| arms (outer) | 1.0 | 0.42 | 0.55 | the sleeves, 0.25 |
| boots (outer legs) | 1.0 | 0.36 | 0.5 | the pants, 0.25, and the leggings |
| leggings (inner body, legs) | 0.5 | 0.38, 0.3 | 0.4, 0.35 | the pants, 0.25 (legs are shrunk 0.1 by vanilla) |

Build from vanilla's mesh so the pivots stay standard, replacing each part at its own deformation
(`SuitModels.mesh(head, body, arms, legs)` does this, legs and the left arm mirrored):

```java
MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(body));
PartDefinition root = mesh.getRoot();
root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
        .addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(head)), PartPose.ZERO);
root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO); // frees the hat's texture area
// ... body, right_arm, left_arm, right_leg, left_leg the same way, at their own deformations
```

## 3. 3D details

Add each detail as a **child of the part it belongs to**, in that part's own coordinates, so it
moves with the limb and shows only when that piece is worn (the armor layer shows the head for
helmets, body and arms for chestplates, body and legs for leggings, legs for boots):

```java
root.getChild("body").addOrReplaceChild("plate", CubeListBuilder.create().texOffs(50, 0)
        .addBox(-3, 1.5F, -2.95F, 6, 5, 1), PartPose.ZERO);              // raised chest plate
root.getChild("right_arm").addOrReplaceChild("band", CubeListBuilder.create().texOffs(32, 4)
        .addBox(-3, 7, -2, 4, 1, 4, new CubeDeformation(0.5F)), PartPose.ZERO);   // a band round the forearm
```

Part frames (pixels, y down): head box `(-4,-8,-4)` 8x8x8 from the neck; body `(-4,0,-2)` 8x12x4
from the neck; right arm `(-3,-2,-2)` 4x12x4 from the shoulder (left arm `(-1,-2,-2)`, mirrored);
legs `(-2,0,-2)` 4x12x4 from the hip. A detail that wraps a part is the part's box with a little
more deformation (a band at 0.5 over a body at 0.42); give it a three-axis deformation
(`new CubeDeformation(x, y, z)`) so it is thick round the limb but not tall (a belt at `(.85, .3, .85)`). One that
stands out is a box placed just outside the surface (the chest plate's front is at z -2.95, the body's at -2.42).
Mirror left-side details with `.mirror()` so they share texture. Keep details thin: one pixel stands out clearly.

Turned details use `PartPose.offsetAndRotation`. In a part's frame a positive `yRot` turns a box that points to -z
(forward) toward -x, and a positive `xRot` tips a forward box down (or a box behind, +z, up at its far end). Swept
fins, angled cartridges and a trefoil's blades are all thin boxes turned this way.

**Rules the suits' photographs taught** (each was a failure first; the stories are in hazards-and-suits.md):

- **A flat emblem a few pixels wide reads as a face.** Three dark blobs round a dot are eyes and a mouth: every
  7-pixel trefoil read as a creeper. Build a small emblem in 3D (the radiation coat's trefoil is three wedge blades,
  each a narrow inner box and a wide outer one, turned to its true angles, with a z deformation of -0.35 so it stands
  barely off the label), or pick a mark that has no face in it (stripes, a V).
- **Fins that rise past the crown read as horns** from behind. Keep head fins low, swept and flared outward.
- **Bulk reads as plate armour.** Shoulder caps and guards past about 0.6 look like pauldrons on a suit.
- **Two small openings read as a socket.** Use three or more slits for a vent or grille.
- **A glowing layer over armour must use the armour's layering** (`VIEW_OFFSET_Z_LAYERING`) or it fails the depth
  test behind the armour and never shows. Copy `EclipseArmourModels.Seams` (vanilla eyes plus that layering).
- **Seams are thin lines, at most two rings a limb,** and plates are shaded softly: a bright top row and a near-black
  foot on every plate turned the Eclipse armour into stripes.

**For a new set, write its boxes with `client/ArmourBoxes`** (the Eclipse armour's and the four ores' sets do:
`client/EclipseArmourModels`, `client/ore/OreArmourModels`). One line a box, on `one`, `twin` or `pair`, and the texture
generator reads those same lines (`tools/armour_boxes.py`), so a box is never written down twice. Three things their
photographs taught: a thin blade or disc must *cut into* the plate under it (0.1 of a pixel), because one that only touches it
flickers and one that misses it floats; two boxes must never share a plane; and a big shape behind the shoulders (a ring, a fan of
rays) says who it is from further off than any emblem.

## 4. Textures

Use a **128x64 texture** (`LayerDefinition.create(mesh, 128, 64)`) with vanilla's 64x32 layout in its top-left corner
(head 0,0; body 16,16; arm 40,16; leg 0,16). Vanilla's size has no room for real details. Details take the hat area
(x 32-64, y 0-16, freed in step 2) and everything right of x 64. A box at `texOffs(u, v)` sized w x h x d uses a
(2d+2w) x (d+h) block: top `(u+d, v)` w x d, bottom `(u+d+w, v)` w x d, right `(u, v+d)` d x h, front `(u+d, v+d)`
w x h, left `(u+d+w, v+d)` d x h, back `(u+2d+w, v+d)` w x h. The "right" face is the -x side; its last column
touches the front. The "left" face's first column touches the front; the top face's last row touches the front.

**Paint box by box.** The generator lists every box of the model by name, offset and size (`RAD_OUTER`, `VEL_OUTER`
and the rest in `tools/generate-suit-textures.py`; `RIME_BOXES` and `BEDROCK_BOXES` in the conjured one) and paints
each face with the tone of its direction (`TONE`: tops brightest, undersides darkest), so every piece is lit as one
solid thing. `check_layout` reads the Java and stops the generator if a box is missing, sized differently or overlaps
another's texture. Keep that check in any new generator, and change the Java and the list together. Entity lighting
darkens side faces further: paint a white detail on a side brighter than the same white on the front, or it reads grey.

Draw every texture with a Python script (standard library only, deterministic). Run it with
`py -3 tools/generate-suit-textures.py` on Windows (`python3` elsewhere); it writes the worn layers to
`assets/heroesevolved/textures/models/armor/<name>_layer_1.png` (head, chest, boots), `_layer_2.png` (leggings) and
their `_overlay` versions. The two suits' item icons are in `tools/generate-item-icons.py`: draw them last, from a photograph of the
suit worn ([item-art.md](../../../docs/agents/item-art.md)). Never edit those PNGs by hand.
For a dyeable set, register two `ArmorMaterial.Layer`s (`""` dyeable, `"_overlay"` not), give the
items a default `DataComponents.DYED_COLOR`, tag them `minecraft:dyeable`, register an item color
handler for layer 0, and paint the base in light grey with the trim and under-layer in the overlay. The overlay must be
clear wherever the dye should show; a cut-out in it (an emblem's shape) shows the dye through it.

Boots worn alone must stop at the shin, and leggings at the belt: boots and leggings use separate layers (or, for a
layer-drawn armour, their own copies of the leg and body boxes; conjuring.md, "Boots and leggings").

Item icons: 16x16 character masks, one colour per character, shaded by the outline (lit where the pixel above or left
is clear, dark below or right); a dyeable set splits one mask into a base and an overlay (`icon()` and `suit_icons()`).
Show the worn piece's own details, and check the icon at its real size: a small emblem there reads as a face too.

## 5. Wiring

- Register the layer definitions in `EntityRenderersEvent.RegisterLayerDefinitions`, bake them
  lazily from `Minecraft.getEntityModels()`, and drop the baked models in `AddLayers` (a resource
  reload).
- Return them from an `IClientItemExtensions.getHumanoidArmorModel` registered in
  `RegisterClientExtensionsEvent`; NeoForge copies the body's pose onto the returned model.
  Leggings get the inner model; everything else the outer one.
- Armor values, durability and repair live in an `ArmorMaterial` (`hazard/SuitMaterials`); add the
  items to the `minecraft:{head,chest,leg,foot}_armor` and `enchantable/*` tags.
- The rest of a new set: the items (`hazard/SuitItems`, `SuitArmorItem`), item models and icons, `en_us.json` names, and
  how it is made: always the Suit Fabricator, never a crafting or smithing recipe (the user, December 25, 2026: "our armor
  should be made with that machine"). Add a line to `SuitPatterns.suits()`, materials matched by tag so other mods' work.
  The Fabricator's tabs and JEI's page both read it, so a new piece shows in both by itself; anything else goes through
  the checklist in [compat.md](../../../docs/agents/compat.md).
- If the set protects against something, add a `Suits.Kind` and answer through `Suits` (a quarter a piece); never add a
  special case in the hazard's own code.
- Mobs and armor stands draw the same model through the same `IClientItemExtensions`; check both in the preview.

## 6. Photograph it

Never judge armor from its texture alone. Photograph it up close with `uitest/SuitPreview`
(`./gradlew runClient --init-script tools/suit-preview.init.gradle`, shots in `build/suit-preview/screenshots/`); add
`-PsuitsOnly` for quick rounds, which stops after the suits. Its close-up set (`closeUps`, shots `03a` to `03m`) is the
one to copy for a new set:

- each suit from the front, back and side, at the head, and from a low quarter (the camera fixed with
  `TempestCamera.fix`, the player alone);
- a dyeable set in four dyes, on the player and on armor stands;
- each piece worn alone and mixed with vanilla armor, front and back (boots over iron leggings must stop at the shin).

Look at every shot and check: no skin pokes through; details sit on the body (not floating, not sunk); mirrored
details match; dyed and undyed both read; nothing is bulkier than the reference; the silhouette breaks the outline from
behind; and no emblem, vent or pair of lenses reads as a face or a socket. Expect several rounds. Hide chat in previews
(`options.chatVisibility().set(ChatVisiblity.HIDDEN)`). The preview's flag is `heroes.preview.suits`; it passes or
fails honestly through `tools/preview-result.gradle` ("PREVIEW PASSED"). Show the user the shots beside a before shot,
and say what was changed from any reference picture they gave and why.
