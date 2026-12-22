# Minecraft Comes Alive: notes for agents

How Heroes Evolved works with MCA Reborn (NeoForge 1.21.1, pinned at 7.7.36 by Modrinth version ID `S2Ln2tIn`). What the
player sees: [minecraft-comes-alive.md](../minecraft-comes-alive.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## The rules

- **Never spawn a villager with `EntityType.VILLAGER.create` and `addFreshEntity`.** With MCA that call answers false, the
  object you hold is thrown away, and a stranger with a new UUID appears a tick later.
  - A scripted body (a story scene, anything held by reference and posed): `Villagers.actor(level)`, then add it as usual.
    It is always vanilla.
  - An ordinary person: build a vanilla villager, then `Villager in = Villagers.enter(level, v)`, and **use `in`**, which
    may be a different object with the same UUID. Set `NoAI` after `enter`: a no-AI villager counts as an actor.
- **`instanceof Villager` is already the right question.** MCA's humans (`mca:male_villager`, `mca:female_villager`)
  extend `Villager`, so finders, filters, tags and Jade's `Villager.class` provider all see them. Don't add a second
  "is this a villager" helper, and never compare `getType()` with `EntityType.VILLAGER`.
- **Read brain memories with `hasMemoryValue` first.** MCA has its own brain profile. It has every memory we write
  (`WALK_TARGET`, `LOOK_TARGET`, `HEARD_BELL_TIME`, `JOB_SITE` and the rest) but not, for example, `ANGRY_AT`, and
  `getMemory` throws on a module the brain doesn't have.
- **Only `compat/mca/McaLink` imports MCA.** It is built only when MCA is loaded (`Villagers.bridge`), and everything
  else goes through the `Villagers.Bridge` interface. Each call is guarded, and a failure logs once and switches the link off.

## How MCA really works (read from its source, checked against the jar)

- **The swap.** A mixin on `ServerLevel.addEntity` (and `ProtoChunk.addEntity` for worldgen) hands any plain `Villager` to
  `SpawnQueue` and answers false. The queue later discards it and spawns a human with a **new UUID**, copying only name,
  age, type, job, trades, tags and a few flags. Persistent data and attachments are lost.
- **Spawn reasons decide it.** A villager with no reason counts as `natural`, which is allowed by default along with
  `structure`. `Villager.finalizeSpawn` records the reason, so `McaLink.holdBack` finalizes with a quiet reason MCA isn't
  configured for. This works even when the link is switched off, because losing a story's cast is the worst failure.
- **`/mca-admin convertVanillaVillagers`** queues villagers already in the world. `McaLink.tick` runs before the levels,
  takes those back out of the queue by reflection, and either swaps them with everything kept or, if `Villagers.staysAsIs`
  says a scene or event holds them by reference, leaves them vanilla.
- **Right-clicks.** MCA answers `interactAt`, which the game tries before the plain use, so `EntityInteract` never fired
  on its humans: favours, markets, mimicry, touch powers. `McaLink.usedAt` posts a plain `EntityInteract` first and lets
  MCA's menu open only if nothing took it. Crouched, it passes the use on, so carrying gets it and MCA's `mobInteract`
  still trades. It doesn't post when MCA wouldn't answer, or the game's own event would make two. In the new world's towns
  `town/TownTalk` takes that event and opens the dialogue box first; a reply there opens MCA's menu by calling
  `interactAt` on the person directly.

- **Founding a village.** MCA makes one in two places, both in `VillageManager`: `processExternalBuilding` (its people
  report every point of interest within 48 blocks when they have no village) and `commitInitialRoom` (a player's
  Blueprint). `mixin/McaVillageFoundingMixin` asks `McaLink.refuseVillage` first, which refuses wherever
  `Villages.inVillage` says there is none. It answers with MCA's own "not a building" result, so MCA carries on as it does
  for any place it turns down; the Blueprint's user is told why in chat. Buildings added to a village MCA already has go
  another way and still work. The mixin has `require = 0` and full descriptors, so a changed MCA is left as it is.
  Test: `McaCompatGameTests.aFamilyAtHomeFoundsNoMcaVillage` (`-Pmca`).
- **The first join.** `ServerInteractionManager.onPlayerJoin` (server side) checks `PlayerSaveData.isEntityDataSet`; for a
  player without MCA data it either launches the destiny screen (`Config.launchIntoDestiny`: `OpenDestinyGuiRequest`,
  plus 3 minutes of Invisibility and Health Boost until the screen closes), or toasts "Set your destiny!"
  (`allowDestinyCommandOnce`) or "Customize your player!" (`allowFullPlayerEditor`). `/mca destiny` is allowed by
  `allowDestinyCommandOnce`/`MoreThanOnce` (operators always), and `DestinyMessage` teleports only if
  `allowDestinyTeleportation`. A player is drawn with MCA's renderer only once that data is set
  (`MCAClient.useVillagerRenderer`), so with no destiny they stay vanilla players.
- **Our story owns the start.** `McaLink.keepTheStart` sets those five fields false on `Config.getInstance()` (in memory,
  never `save()`) at `ServerAboutToStartEvent` and every 20 server ticks (`Villagers.tick`), with its own `startBroken`
  flag so a change in MCA leaves the swaps working. Every check is on the server, so a dedicated server needs nothing on
  the client. The limited editor (`allowLimitedPlayerEditor`) stays: dressing up through it is the player's own choice.
  Caveat: MCA's chat-AI commands call `Config.save()`, which writes our values into the pack's file.

## Reusable patterns

- **Swap a body through NBT** (`McaLink.swap`): save the old one, load it into the new one, then `finalizeSpawn` for what
  MCA generates (face, clothes, personality, parents, a name if there was none). Two things had to be handled: saved
  attributes carry vanilla's base values (keep the new body's bases, and the modifiers, which is how a gift's health
  survives), and vanilla's `random_spawn_bonus` modifier must be stripped, or `finalizeSpawn` throws on adding it twice.
- **Follow the other mod's settings.** `McaLink.become` asks MCA's `overwriteOriginalVillagers`, dimension blacklist and
  `shouldGetConverted`, so a pack that keeps some villagers vanilla keeps ours vanilla too.
- **A mod that changes the world is opt-in for dev runs.** Unlike JEI and Jade, MCA is only in `localRuntime` with `-Pmca`,
  because it replaces villagers in every test fixture that spawns one directly.

## Effects on MCA's people (checked December 2026)

Every effect was photographed on an MCA person beside a vanilla villager (`uitest/McaEffectsPreview`). Frost, the
Supercharge field, radiation, stuns and meltdowns (with their outlines), stopped time, the telekinetic grip, the carry
pose, a gift turning someone renegade and a shapeshifter becoming a vanilla villager all worked unchanged. Three did not:

- **How MCA draws a person.** `VillagerLikeEntityMCARenderer` is a `HumanoidMobRenderer` whose own model is never drawn
  (`getRenderType` is null): skin, face, clothes and hair are `VillagerLayer`s with models of their own that copy the
  pose. The model is a `HumanoidModel`, not a `PlayerModel`, so the player rig (`PlayerModelMixin`, `BodyMotion`) never
  reaches it; bend a person with `RenderLivingEvent.Pre` transforms (`EntityCarryPoseRenderer`), which every layer
  follows. Layers drawn by our renderers on top (frost shells, fields, outlines) work as on any mob.
- **A copy of a person must copy their look.** MCA keeps a person's look in synced entity data (clothes, skin, hair and
  its five parts, colours, genetics, traits; `CTrackedEntity.getTypeDataManager()`). A fresh entity of the same type is
  a blank brown body with a nose. The client-side copy (`VibeEchoes`) copies the source's synced values
  (`getEntityData().assignValues(source.getEntityData().getNonDefaultValues())`, in try/catch) while the source is in
  view. A copy that outlives its source, or crosses the network, carries the look as a tag: `Villagers.look(body)` and
  `Villagers.dress(body, look)` (`McaLink` saves and loads through MCA's `CDataManager`, dropping `AgeState` and `GrowthAmount` and then `setAge(0)`, so a
  child's look makes a grown body). `ShapeshiftForm` keeps it as `Look(source, name, data)`, so each person is a form of
  their own (`key()` is `type@uuid`), and `MorphClient.creature` dresses every stand-in, the decoy and the form wheel.
  This works on a dedicated-server client too: the tag is the data itself, not a clothing list the client may lack.
- **A name tag drawn inside a bent render bends with it.** MCA shows every person's name, and a carried person's tag
  lay on its side. `RenderNameTagEvent` comes inside the same render, on the same pose stack; `EntityCarryPoseRenderer`
  replaces the bent entry (`PoseBracket.bent`) with a plain move to just above the carried head, and the render's Post
  writes it back. Any new bend of a whole body that can have a name needs the same.

## The mayor and statues on MCA's people (Trello #269, #273, December 2026)

Checked with `py -3 tools/test.py MayorGameTests -- -Pmca` (the tests bring their people in through `Villagers.enter`,
so with MCA they are humans, and one asserts it) and photographed with
`./gradlew runClient --init-script tools/mayor-preview.init.gradle -Pmca` (shots in `build/mayor-preview-mca/`).

- **A mayor is marked by an entity tag** (`Mayors.TAG`), because MCA's swap gives a new UUID and copies tags;
  `Mayors.mayor` finds the tag again when the UUID is gone.
- **MCA's names are custom names.** `VillagerEntityMCA.setCustomName` also sets its own name, and every human gets one
  at `finalizeSpawn`, so `Mayors.appoint` keeps it (`hasCustomName`) and only names a nameless vanilla villager, whose
  name the swap then carries over. A nameless villager's `getName` is its trade ("Unemployed"): say "one of X's
  people" instead.
- **MCA's own jobs.** `outlaw`, `pillager`, `cultist`, `mercenary`, `adventurer` and `child` are not townsfolk and are
  never chosen (`Mayors.fit`, by the profession's path, so no MCA class is named).
- **Trades start in `Villager.startTrading`, whoever opens them.** MCA's Trade button (`VillagerCommandHandler`) calls
  it like vanilla's click, and it prices through the private `updateSpecialPrices`; `mixin/StatueDiscountMixin`
  injects at its tail. An `EntityInteract` price diff (the first version) stayed on the offers when MCA's menu opened
  instead of the trade screen, and the next customer would have got it.
- **The sash layer** goes on every renderer whose type is in the `mca` namespace with a `HumanoidModel`: the parent
  model is posed every frame even though MCA never draws it, so a layer on its `body` follows the person.

## Not MCA's doing

- **Two notice boards side by side** on an MCA world (December 2026) came from one village having several bells, not
  from MCA: MCA registers no point-of-interest type and places no bells. See "A village is not a bell" in
  [village-events.md](village-events.md). Check what the save says before blaming the other mod.

## Testing

- `py -3 tools/test.py compat TravellerBodiesGameTests -- -Pmca` runs the compat tests with the real MCA. Without `-Pmca` the same tests check plain vanilla spawning.
- MCA's classes are reached in tests only through `McaTestCalls`, so the suite still loads without MCA.
- `aNewPlayerGetsTheStoryNotMcasDestiny` switches MCA's start back on, waits for `keepTheStart`, then runs MCA's
  `onPlayerJoin` on a `FakePlayer` (its connection swallows packets): no Invisibility, no MCA body.
- **The whole suite under `-Pmca` is not a meaningful check.** Most fixtures spawn with `EntityType.VILLAGER.create` and
  `addFreshEntity`, which MCA swallows. Test a system on an MCA body by bringing them in with `Villagers.enter`.
- Photographs: `./gradlew runClient --init-script tools/mca-preview.init.gradle -Pmca` (`uitest/McaPreview`) stands a
  story villager beside MCA humans and checks on the client what each one really is.
- `./gradlew runClient --init-script tools/mca-effects-preview.init.gradle -Pmca` (`uitest/McaEffectsPreview`) puts
  each effect on an MCA person beside a vanilla villager (14 shots in `build/mca-effects-preview/screenshots/`) and
  reports `MCA_EFFECTS PASS/FAIL`. Its meltdown runs last, because its fire burns the others, and it plays on Normal,
  because Peaceful removes the renegade it makes.
