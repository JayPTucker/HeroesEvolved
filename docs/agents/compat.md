# JEI and Jade (and other optional mods): notes for agents

How Heroes Evolved works with the two optional "what is this" mods the modpack ships: JEI (recipes and items) and
Jade (the overlay naming what you look at). What the player sees: [jei-and-jade.md](../jei-and-jade.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md). The third optional mod, Minecraft Comes Alive,
changes the world rather than describing it and has its own notes: [mca.md](mca.md).

## When you add anything JEI or Jade can see

Every new item, block, block entity, entity, mob, machine, recipe or disguise goes through this list in the same
change. Players see JEI and Jade before they read any doc, so a gap here shows on day one. `compat/NamesGameTests`
checks the first two boxes for everything registered (a name for every item, block, entity, effect, power, damage type
and painting; every item in a creative tab or hidden): it found the stun gun left in neither after the Last Day stopped
handing it out (December 2026). A prop a rework stops using goes in the hidden tag; keep its id.

**Items and blocks**

- [ ] A name in `en_us.json` (`item.heroesevolved.*`, `block.heroesevolved.*`), even for a block with no item: JEI
  and Jade both show it. `entity.heroesevolved.*` for every entity type, internal ones included.
- [ ] In the creative tab (`ModItems.TAB`, or the area's `tab(...)` like `SuitItems.tab`), unless it can't be had.
- [ ] Can't be had (a tab icon, an admin-only or story-only item)? Add it to
  `data/c/tags/item/hidden_from_recipe_viewers.json`. A block with no item needs nothing: no viewer can list it.
- [ ] A picture that sits with the others: [item-art.md](item-art.md) has the look, the generators and the preview.
- [ ] Found rather than crafted (an ore, a boss drop, something a power or a scene gives)? Add an info page in
  `HeroesJeiPlugin.registerRecipes` (`info(...)`) and its `jei.heroesevolved.info.*` line.
- [ ] A new ore? Draw only the lumps (`tools/ore_overlay.py`: lit top-left, shadowed bottom-right, a crevice grey
  for its host) and let the block model lay them over vanilla's own `minecraft:block/stone` or `deepslate`
  (`render_type` cutout, two cube elements; copy `lead_ore.json`). Full textures with a host we drew ourselves read
  as foreign next to vanilla ores and ignore resource packs (Trello #246). Photograph with `ore-preview.init.gradle`.
- [ ] Several stacks of one item that mean different things (a component that changes what it is, not just a charge)?
  Register a subtype interpreter (`HeroesJeiPlugin.registerItemSubtypes`), or JEI shows only the first.

**Recipes and machines**

- [ ] Crafting, smelting, blasting, stonecutting and TaCZ workbench recipes in `data/heroesevolved/recipe/` show by
  themselves; nothing to add.
- [ ] A machine or bench with its own rules gets a category in `JeiCategories` built **from the machine's own rule**
  (its patterns list or its `result(...)` method; never retype the recipe), a catalyst, a click area on its screen's
  arrow, and a transfer handler if its input slots take items in order.
- [ ] A screen that draws outside its `imageWidth` × `imageHeight` (a side panel, a tab strip) needs
  `IGuiContainerHandler.getGuiExtraAreas`, or JEI's list covers it.
- [ ] A machine with stored energy, items or progress: energy and inventories show in Jade by themselves through
  NeoForge capabilities; progress needs a `registerProgress` entry (`JadeProviders.LabProgress`); anything else worth
  knowing at a glance (on/off, radius, mode) is a provider like `JadeProviders.Dampener`.

**Entities and mobs**

- [ ] Purely visual or internal (a marker, an anchor, a thrown effect)? Make it not pickable and add a `hideTarget` in
  `JadeClient.register`. Never hide a vanilla type we borrow (`BlockDebris` is the vanilla block display).
- [ ] Named characters (bosses, story actors) need a real name (`getName` or a custom name), never the type key.
- [ ] Anything that changes how an entity **looks** on a client (a disguise, a stand-in body, hiding it, drawing it
  somewhere else) must be answered by `MorphClient.seenAs`, `UnseenClient.concealed` or `TimeVeilClient.standOn`, the
  questions Jade asks. Add a branch to one of them; never a second copy in the Jade code. Otherwise Jade names the
  real entity and gives the power away.
- [ ] A mob with a state players should read at a glance (a power, a phase, a countdown) can get a line through an
  `IEntityComponentProvider` in `JadeClient`, read from what the client already has, with its
  `config.jade.plugin_heroesevolved.*` name.

**Keys**

- [ ] A new key binding uses `ModKeyMappings.PLAY`, so it never fires in a menu where JEI's keys work.

**Check it**

- [ ] Add a scene to `uitest/CompatPreview` for anything Jade should name differently (a check through
  `CompatPreviewJade.target()`), run `tools/compat-preview.init.gradle`, and look at the shots.

## How they are wired

- **Optional, compile-only.** `build.gradle` compiles against JEI's API (`mezz.jei:jei-1.21.1-{common,neoforge}-api`
  from `maven.blamejared.com`) and Jade's jar (Modrinth maven, pinned by version ID like the other mods), and puts both
  in `localRuntime`, so every dev run, preview and game-test server has them. Versions are in `gradle.properties`
  (`jei_version`, `jade_version`). `-PnoJei` and `-PnoJade` leave one out, to check the mod without it. Neither is in
  `neoforge.mods.toml`: the mod needs neither.
- **JEI's mod jar needs `net.mezzdev.config`** from the same maven; the repository filter includes that group, or the
  runtime classpath fails to resolve.
- **One package per mod.** Only `compat/jei` imports JEI and only `compat/jade` imports Jade, the same rule as
  `TaczLink` and `RadioLink`. Each is entered through its plugin annotation (`@JeiPlugin`, `@WailaPlugin`), which the
  other mod finds by scanning; nothing else in the mod names those classes, so without JEI or Jade they are never
  loaded. Every registration step runs in `guard(...)`, which catches `Throwable` (an API change shows up as a
  `LinkageError`), logs once and skips that step; Jade's runtime callbacks catch and switch themselves off the same way.
- **Jade's common half runs on a dedicated server.** `HeroesJadePlugin.register` (server data and progress providers)
  must not touch client classes; everything that does lives in `JadeClient`, called only from `registerClient`.

## JEI

- **Vanilla-type recipes show by themselves**, and TaCZ ships its own JEI plugin (`com.tacz.guns.compat.jei`) that
  shows every `tacz:gun_smith_table_crafting` recipe, ours included, in one category per TaCZ table (uids like
  `tacz:gun_smith_table/tacz_ammo_workbench`: the EMP grenade lands at the Ammo Assembly Table). Nothing to add for
  either; find TaCZ's category through a recipe's output, never by a guessed uid.
- **Our three machines** are categories in `JeiCategories`: the Suit Fabricator (from `SuitPatterns.all()`, a tag
  ingredient cycling through every item that counts), the Centrifuge (from `CentrifugeBlockEntity.spins` and `pulls`) and
  the Synthesis Station (each brew from `ore/Brews.all()` and the Formula's own rule). Times and costs come from
  `MachinePower.Spec`. **Read the machine's own rule; never retype a recipe**, so JEI can't show something the machine
  wouldn't make.
- **One page for many things.** A lining or a repair fits hundreds of pieces, so each is one page whose slots cycle
  together (`createFocusLink`): press U on iron boots and the page shows iron boots, in and out. Building those lists walks
  the item registry, so `SuitPatterns.Need` keeps its list for a minute: asked every frame, it cost the frame rate.
- **The + button** is `JeiTransfers`, not JEI's basic handler, because ours does more than move items: the Fabricator's sends
  the piece's number as a menu button (`SuitFabricatorMenu.FILL + index`), and the server picks the piece and sets out what it
  can. Short of something, return `createUserErrorForMissingSlots` with a `COSMETIC` type and the button still works, orange.
- **Click areas** read the screens' own constants (the figure's bay, the rotor, the column).
- **Hide with the tag, not code.** `data/c/tags/item/hidden_from_recipe_viewers.json` (the convention tag that JEI,
  EMI and REI read) hides the Eclipse Emblem. Blocks with no item (frost constructs, assembled matter) never reach a
  recipe viewer, so need nothing.
- **Info pages** (`jei.heroesevolved.info.*`) cover what is found rather than crafted: ores, blood, the boss drops,
  the EMP grenade's table, and how the fabricator, the dampener's screen and the healing pod are used.
- **Our screens draw inside their own bounds**, so JEI's list never covers them and they need no exclusion areas. A
  screen that draws outside `imageWidth` (a side panel) must add a `IGuiContainerHandler.getGuiExtraAreas`.

## Jade

- **Name what the eye sees.** A ray-trace callback (`JadeClient.seen`) swaps Jade's target before anything is drawn:
  a body this client can't see (`UnseenClient.concealed`: Fade, Vanishing Touch, the time veil) is looked through to
  the block behind it; a veiled player's still stand-in (`TimeVeilClient.standOn`) is named as them; a shapeshifter, a
  creature wearing a Borrowed Face and a Decoy are named as the body drawn for them (`MorphClient.seenAs`), with
  `serverConnected(false)` so no server data about the real body is asked for. One of a Duplicator's bodies shows its
  owner's own hearts, or the bar would say which one they are in. Any other mod that names what you look at
  should ask the same two questions, not copy them. Nothing is named over a scene: no tooltip while a film plays (the
  Last Day's ending, the eruption, the theft), nor over a player's double (`StoryActorEntity.doubleOf`: your past
  selves on the way back, a vision's figures), over which Jade once showed "Dev" and a row of hearts. Ask
  `TempestCamera.covered()`: the films, eyes still opening (`DazeView`: "Dirt" stood on the closing eyelids in the crater) and
  the dark between the films and the fall. Hiding our HUD layers does nothing to Jade, which isn't one.
- **Two boxes that share a corner of the screen: ours stays, Jade's moves.** `addBeforeRenderCallback` may change the box's rectangle
  just before it is drawn. The flare's countdown (`FlareHudOverlay.bottom`) and a field note (`PlayerGuidance.cardLeft`, `cardBottom`;
  the card is 240 wide, so at a large GUI scale it covered the box) each record where they were drawn this frame.
- **A full-screen wash in a HUD layer must not write depth.** Jade draws in `RenderGuiEvent.Post`, after every layer but
  at a lower depth. A plain `GuiGraphics.fill` writes depth, so the Eclipse's faint tint (below the hotbar) hid Jade for
  most of an Eclipse, and every power's flash hid it too (December 2026). Use `fill(RenderType.guiOverlay(), ...)`, as
  `EclipseOverlay` and `ScreenTintOverlay` do. Jade keeps its target meanwhile, so `CompatPreviewJade.target()` can't see
  this: `CompatPreview.jadeDrawn` looks for the tooltip's text in the photograph.
- **Hidden types.** Carry anchors, ghost blocks and flying rubble are `hideTarget` (they aren't pickable either).
  `BlockDebris` is the vanilla block display, which is never pickable, so Jade looks straight through flying rocks; a
  type that is shared with other mods must not be hidden by type.
- **Extras.** A gifted mob's power and rarity (`ClientGifted` state, the power name from `MimicColors.power`), a
  meltdown warning (the `VILLAGE_MELTDOWN` piece bound to the villager), the dampener's field (block state plus a
  server data provider for radius and upkeep; Jade draws the FE bar itself from the energy capability), the lab
  machines' progress (`registerProgress` with the same UID on both sides), and ice as the frost construct's icon.
- **Config names** for every provider UID are `config.jade.plugin_heroesevolved.<path>` in `en_us.json`.

## FTB Quests (Trello #295)

- **A file, not an API.** `compat/ftbquests/FtbQuestsChapter` writes `config/ftbquests/quests/chapters/heroes_evolved.snbt`
  on `ServerAboutToStartEvent` at `HIGHEST` priority (FTB Quests loads its quests on the same event, through
  Architectury, at normal priority), only when FTB Quests is loaded, the file is missing and `compat.ftbQuestsChapter`
  is on. Nothing imports FTB classes, so an FTB update can't break us; the worst is a chapter it can't read.
- **Its tasks read our advancement, and it pays nothing.** Each quest has FTB's `advancement` task on
  `heroesevolved:objectives` with `criterion: "<objective id>"` (FTB 2101 supports a criterion). The objective itself pays its reward at once
  (`Objectives.pay`), so a quest has none; one of our chapters from before January 2027, whose `command` rewards ran a claim that is gone, is moved to
  `.old` and written again (`outdated`). Each quest has `disable_toast: true`: our own toast says what was paid, and
  FTB's "Quest completed!" was a second toast for the same moment. The hidden advancement (no `display`, so no toast or chat) has one criterion per objective, and
  `ObjectivesGameTests` fails if they drift from `Objectives.ALL`.
- **FTB's SNBT, written by hand:** tab-indented, one entry per line, no commas; item stacks as
  `{ count: N, id: "..." }`; 16-digit upper-case hex ids hashed from what they name (stable across writes). Titles
  are inline in English (read from our own `en_us.json` in the jar, since a dedicated server has no client language);
  FTB moves them into its `quests/lang` files the first time someone edits the chapter in game.
- **To see it:** `-PftbQuests=<a mods folder>` adds FTB Quests, FTB Library, FTB Teams and Architectury from that
  folder to dev runs (a modpack's own mods folder works); `objectives-preview` opens FTB's book on the chapter.

## Camera Mod (henkelmax's, id `camera`)

- **A film lowers a raised camera** (December 24, 2026; it goes in the 2.0 pack). `compat/camera/CameraLink` is the one class
  that talks to it, by name, on the client only: while `TempestCamera.covered()` (our films, `TempestCamera.filming()`, and
  shut eyes, which Jade's tooltip asks too) has the view, it sends the mod's own "Esc" packet and takes its filter off.
- **What went wrong without it:** the viewfinder keeps its own zoom, and only asks whether the camera is still up in
  `RenderGuiLayerEvent.Pre`, which our films cancel. So it went on believing it was up, and a film with its own lens ran at the
  viewfinder's ("Fight or Flight" half as wide again). Lowering the item alone doesn't cure that: it never hears of it.
  `CameraViewfinderMixin` (applied only with the mod, `HeroesMixinPlugin.NEEDS`) answers wherever it reads that memory.
- **To check it** (it isn't on our classpath): put its jar in the `mods` folder of any preview's run directory, give the
  player a camera with `camera:active` set in code (the component can't be typed in a command), play a scene with
  `/heroesevolved cutscene play`, and log `ViewportEvent.ComputeFov` at `LOWEST`: it must read the film's lens, not the camera's.

## Armour another mod draws itself (Mekanism's MekaSuit)

- **It has no texture of its own and never goes through `HumanoidArmorLayer.renderModel`,** so anything that paints a piece of armour again
  (`SearedArmor`, `BurntBodies`) misses it. Mekanism swaps in its own layer, a subclass that overrides `render` and puts baked quads
  (blocks' textures, its own shader, which ignores the vertex colour on most pixels) straight into a buffer.
- **`client/aged/BurntQuads` takes the quads on their way to the buffer** (`mixin/BurntLayerMixin`, round every armour layer of a body that burns): puts each corner back
  where it is on a body at rest with the inverse of its limb's pose, cuts the face into pixel-sized squares, and leaves out or
  covers each as a `Burn` says. It names no mod, so any other mod's own armour layer gets the same. A `Burn` is the way to do
  something else to such armour; don't write a second one.
- **Keep what goes over them until the layer is done.** Asking a `MultiBufferSource` for a second kind of buffer ends the first, and the mod still holds it.
- **Their models have no backs.** Cut a hole and the far side of the shell is gone; `inside` draws it, charred.
- **A suit is thousands of small faces.** Worked out afresh each frame, one took 15 ms; now 2 to 4: everything about a spot that never changes is kept
  for each baked face (`Spot`), a row of squares is drawn as one piece between holes, and nothing is laid over the side turned away.
- **Mekanism hides the body under the suit** (`RenderLivingEvent.Pre`), so a hole showed nothing at all: `SearedArmor.shown` draws the hidden parts, only
  where the holes are, since a skin's second layer pokes out of a whole suit.
- **To see it:** `tools/ending-film.init.gradle -Pworn=mekasuit -Pterralith=<a folder with Mekanism's jar>`; [previews.md](previews.md).

## Other mods' gear in our cutscenes, copies and effects

Mekanism's suit and an enchanted sword crashed Sylar's ending for everybody (December 29, 2026: `Duplicate delegates`, `BurntBodies`). A body we draw
ourselves is drawn with whatever every mod has hung on it, in a place none of them was made for. `tools/shared-buffers.py --check` fails, here
and on GitHub, for the first two of these:

- **What isn't to be seen goes to `new Nowhere()`** (`client/effects/Nowhere`), **a new one each time a buffer is asked for.** An enchanted thing is
  drawn into its glint's buffer and its own at once (`VertexMultiConsumer`), and the game throws if the two are the same object. One kept in a field and
  handed out for both was in seven places. The same goes for a consumer that collects what is drawn: one for each kind, sharing the list (`AgedItems.Faces`).
- **Every renderer called for a body of ours goes through `Careful.draw(what, pose, buffers, to -> ...)`** and draws into `to`. If it fails, that body isn't
  in the picture and the rest is. Each layer of it is tried by itself (`mixin/BurntLayerMixin`), so a broken helmet is missing and its wearer isn't.
  Catching alone isn't enough, which is why nothing should have its own `try`: what failed may leave the pose deeper ("Pose stack not empty") and half a
  corner in a buffer ("Missing elements in vertex" when it is drawn, much later), and `Careful` puts both right. While a cutscene is on, everybody in the
  world is drawn so too (`mixin/MirageSliceMixin`). For a portrait in a screen, `Careful.layers(() -> ...)` round the game's own call.
- **Buffers of our own are `new OwnBuffers()`, never `MultiBufferSource.immediate`,** for anything that can be worn or held: `immediate` has room for one kind
  and ends it when another is asked for, and whoever still holds the first gets "Not building!". An enchanted helmet seen through a Breach did. (ImmediatelyFast,
  in the modpack, hides this; a game without it crashes.) Call `endBatch()` after each body that can be seen through, to keep them in order.
- **A source that changes what goes through it extends `Through`,** which is a `BufferSource` as the game's own is: some mods cast it without asking.
- **Anything `Careful` leaves out is in the log once,** with its stack, as "can't be drawn in a cutscene or an effect". It is there for what we can't foresee:
  find out why, and fix it if it is ours.
- **To try it:** `py -3 tools/preview.py <any preview> --with gear` dresses everybody in every set of armour there is, another one in each frame, with
  something enchanted in both hands, and names whatever was left out ("GEAR left out"). `--with mods "-Pmods=<a folder of jars>"` before it puts those mods
  in the game, `--with shaders` after it a shader pack. Every cutscene went through it with a hundred sets from eleven mods of the modpack (January 2, 2027).

## Keys

- **Our keys are in-game only** (`ModKeyMappings.PLAY`, an `IKeyConflictContext` active with no screen open or in
  Mimicry's hold-to-open memory wheel). O (admin) shares its key with JEI's Ctrl+O; NeoForge's `KeyMappingLookup` only
  hands a press to mappings whose context is active, so ours never fire in a menu and JEI's never in the world.
  (`ClientKeyEvents` also skips our keys while a screen is open; the context makes it hold for every path.)
  **NeoForge's Controls screen marks any two bindings on one key red whatever their contexts** (`KeyMapping.same`
  falls back to comparing keys), so a red key there is a warning, not a clash. NeoForge's `isDown()` answers false
  outside the context, which is why a hold-to-open screen that watches its own key must count as inside it. A new key
  uses `PLAY`. R is ours no longer: the ability wheel that held it was removed in December 2026.

## Checking it

- `tools/compat-preview.init.gradle` (`uitest/CompatPreview`, flag `heroes.preview.compat`) photographs Jade on the
  dampener, a spinning centrifuge, a gifted pillager, a pig this client is told wears a cow's face, a hidden
  sheep, a meltdown and a flying rock, and checks what Jade really targets through Jade's `ObjectDataCenter.get()`;
  then JEI's list, our three categories, an info page, the EMP grenade at TaCZ's table, the fabricator beside
  the list, and that no key of ours is live where a JEI key on the same key is. The JEI and Jade calls live in
  `CompatPreviewJei` and `CompatPreviewJade`, touched only when the mod is loaded, so `-PnoJei -PnoJade` runs the same
  scenes without them.
- **Stage in the overworld.** The first run staged in the Last Day's dimension (a new player starts there) and Jade
  targeted nothing in every scene; the driver now skips the prologue and releases the player first.
- **Keep a meltdown far from other subjects.** Even on a 20-minute fuse a melting villager's heat kills whatever
  stands a few blocks away and burns the walls; a hidden villager and then a hidden sheep beside it vanished from the
  client, which made Jade's look-through pass for the wrong reason. The preview now checks the subject is on the
  client before trusting the shot, and stands the meltdown 40 blocks off.
- The game-test server loads both mods too, so the full suite covers a server with them; run a focused suite with
  `-PnoJei -PnoJade` for one without.
- Not photographed: a time-veiled player's stand-in and a shapeshifted player (each needs a second player; the code
  path is the same `seenAs` and `standOn` the preview's creature cases use).
