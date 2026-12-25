# Aerolite: notes for agents

Aerolite (December 21, 2026) is 2.0's End ore: matter that falls up, and the tier past netherite. What players see is
[aerolite.md](../aerolite.md). It comes down with the pieces of the End after the crossing, which the new world builds
(`Impact.endHeap`, [new-world.md](new-world.md)); this page covers only the ore and what it makes.

## Where things are

| Piece | Class or file |
| --- | --- |
| Registry: the ore, the block, raw, ingot | `ModBlocks.AEROLITE_ORE`, `AEROLITE_BLOCK`; `ModItems.RAW_AEROLITE`, `AEROLITE_INGOT`, and the two block items |
| The gear, its armour material, tier, equip sound and the placement type | `aerolite/AeroliteItems` (`HELMET`…`HOE`, `gear()`, `tab(...)`, `TIER`, `IN_DIMENSION`, `EQUIP`) |
| The lift (reach, speed, sinking; players and items) | `aerolite/AeroliteLift`; server side `aerolite/AeroliteEvents`; the local player `client/aerolite/AeroliteClient` |
| Drops that float | `aerolite/AeroliteFloat`, called from `AeroliteMaterialItem.onEntityItemUpdate` (and its nested `Block` item) |
| Armour: lightness, soft landing, the full set's drift | `aerolite/AeroliteArmorItem` |
| Sword and axe throwing foes up | `aerolite/AeroliteWeapons` (`Sword`, `Axe`, `knockUp`, `liftable`) |
| Motes off the ore and up a lift | `aerolite/AeroliteMotes` (called from `AeroliteOreBlock` and `AeroliteBlock.animateTick`) |
| Worldgen: only in `heroesevolved:new_end` | `aerolite/InDimensionFilter`; `worldgen/configured_feature/aerolite_ore.json`, `placed_feature/aerolite_ore.json`, `neoforge/biome_modifier/aerolite_ore.json` |
| Upgrade recipes | Tools: `recipe/aerolite_<tool>_smithing.json` (`"template": []`). Armour: the Suit Fabricator (`hazard/SuitPatterns`) |
| Textures | `tools/GenerateAeroliteTextures.java` (run `java tools/GenerateAeroliteTextures.java [sheet.png]` from the root) |
| JEI and Jade | `HeroesJeiPlugin` info pages `aerolite`, `aerolite_block`, `aerolite_gear`; `JadeProviders.AeroliteLift` (registered in `JadeClient`) |
| Tests | `aerolite/AeroliteGameTests` (`python3 tools/test.py aerolite`) |

## Numbers

| What | Value | Why |
| --- | --- | --- |
| Ore | ancient debris's hardness (30, 1200), diamond tool, light 3, 3 to 7 XP, calcite sound | End stone that resists; a faint glow to find it |
| Veins | size 3 (2 to 4 placed), 3 tries a chunk, 2 to 16 blocks under the surface, island tops only (`OCEAN_FLOOR_WG`) | Uncommon but findable on any island; `random_offset`'s y spread is capped at ±16 |
| Smelting | 200 ticks (blasting 100), 2.0 XP, from raw or the ore | Ancient debris's XP |
| Lift | 6 blocks a stacked block, 48 at most (8 blocks); climb 0.25 a tick, eased (0.3); sink 0.12 a tick | Fast enough to use, slow enough to read; a stack of eight reaches a tall cliff |
| Float | 1.5 over the ground or fluid, bob ±0.12, rises at most 0.15 a tick, searches 24 blocks down | Within a standing player's pickup reach; never drifts off |
| Armour | 4/9/7/4, toughness 3.5, knockback resistance 0, enchantability 18, durability ×40 | One point past netherite a piece; light instead of heavy |
| Lightness | gravity −10% a piece (`ADD_MULTIPLIED_TOTAL`, so a full set is 0.9⁴ ≈ 66%); boots: fall damage ×0 | A full set jumps about 1.75 blocks |
| Full set drift | holding Jump while falling caps the fall at 0.1 a tick (eased by half) | |
| Tools | 2500 uses, speed 10, +5 damage, enchantability 18, netherite's incorrect-blocks tag | One step past netherite (2031, 9, +4, 15) |
| Knock-up | 0.5 a tick up on a hit at ≥ 90% attack strength, times (1 − knockback resistance); skipped under 0.05 | Sword −2.2 and axe −2.9 attack speed |

Every number is a constant in its class, and the tooltips take the lift's as arguments, so a change needs no text edit.

## Reusable patterns

- **A smithing upgrade needs no template item.** `SmithingTransformRecipe` reads its template with `Ingredient.CODEC`,
  which allows `[]`; `Ingredient.EMPTY.test(ItemStack.EMPTY)` is true, so the recipe matches an empty template slot,
  and a template in the slot then stops it. `AeroliteGameTests.netheriteToolsUpgradeWithAnIngotAndNoTemplate` proves
  it through the `RecipeManager` and a real `SmithingMenu` (enchantments and the name carry over). The recipe reports
  `isIncomplete()`, which JEI 19's validator does not check; how JEI draws the empty slot has not been seen in a client.
- **A lift moves the local player on the client;** the server only forgives. Player motion is the client's, so
  `AeroliteClient` steers the `LocalPlayer`; `AeroliteEvents` zeroes the fall distance on both sides, cancels
  `LivingFallEvent` over a lift, and calls `Airborne.moved` so a dedicated server's floating kick spares a player the
  lift holds up ([servers.md](servers.md), "The floating kick"). Copy this for any block that carries players.
- **Steering a velocity that vanilla changes after you set it:** a player moves first, then loses gravity and ×0.98 drag,
  so the velocity it last moved with is `v.y / 0.98 + gravity`; ease from that toward what you want and set it. An item
  entity takes gravity *before* it moves, then drag, so set `wanted + gravity`. With the ease the climb is smooth and
  settles at the top instead of bouncing.
- **Floating drops** use `IItemExtension.onEntityItemUpdate` (called at the start of `ItemEntity.tick`, both sides):
  `setNoGravity(true)` and steer to the ground below plus 1.5. The ground search has a limit (24) and the piece falls
  when it finds none, so nothing can climb into the sky; the rise is capped at 0.15 a tick. The lift's own item handling
  skips them (they ask the lift's top themselves) and skips anything else with no gravity.
- **Hits read their real attack strength in `hurtEnemy`.** NeoForge moved `resetAttackStrengthTicker()` to the end of
  `Player.attack`, so `getAttackStrengthScale(0.5F)` there is the swing's own. `hurtEnemy` runs only for a hit that
  landed, so PvP, shields and invulnerability are already answered. For players set `hurtMarked` so the push reaches
  their client.
- **Who is too big to throw:** `AeroliteWeapons.liftable` asks `Signatures.boss` (Dragon, Wither, Warden, `c:bosses`),
  `MasteryService.boss` (gifted bosses) and `SpaceTimeService.holder` (held in stopped time). Ask it again for any other
  effect that moves a struck foe.
- **Ore in one dimension only.** The new End uses vanilla's End biomes, so a biome modifier on `#minecraft:is_end`
  can't tell it from the old End. The placed feature's first step is `heroesevolved:in_dimension`
  (`InDimensionFilter`, `context.getLevel().getLevel().dimension()`), which refuses every other level. Reuse it for any
  feature that belongs to one of our dimensions.
- **The ore is lumps over vanilla's end stone** (compat.md's ore rule): the block model lays
  `heroesevolved:block/aerolite_ore_overlay` over `minecraft:block/end_stone` as a second cutout cube. The lumps are
  drawn in Java because this Mac has no Pillow; the rules are `tools/ore_overlay.py`'s (lit top left, shadowed bottom
  right, an opaque crevice in the host's tone). Not yet photographed with `ore-preview.init.gradle`.
- **Game tests that rise:** `rewind_empty` is 12×6×12 under a barrier lid, so anything that climbs needs
  `skyAccess = true`; find the floor (`AeroliteGameTests.ground`) instead of assuming relative y 1; the test world sits
  below y 0, so a "highest so far" starts at the first reading, never at 0.

## Not done yet

- No photographs: the ore in end stone, the block, the motes, the armour worn and the icons have been looked at only as
  the generator's enlarged sheet. Photograph with `ore-preview.init.gradle` and an armour preview before release.
- JEI's drawing of the templateless smithing recipes is unseen.
- The equip sound is vanilla chain and amethyst sounds pitched up (`sounds.json`, `item.armor.equip_aerolite`); the
  user may want a sound of their own.
