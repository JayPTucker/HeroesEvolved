# The new world's four ores: notes for agents

Polarite, Dayglass, Nightglass and Ballast (December 25, 2026), and everything made of them. What players see is
[new-ores.md](../new-ores.md); Aerolite, the fifth, has [its own notes](aerolite.md).

**The user's bar for items** (December 25, 2026): "will all of our items have uses and not be complete garbage to have in
chests?" So nothing goes in the mod without a reason to want it, and a new use is a new *rule at work*, not a stat.

**Each ore is one rule,** and everything made of it is that rule again. Ask the rule's class; never write a second copy:

| Ore | Rule | Class | Asked by |
| --- | --- | --- | --- |
| Polarite | It pulls, and it steadies | `ore/Polarity` | `grid/GridDisruption`, `flare/PowerDip` (`steady`); the magnet and the set (`pull`, `bend`) |
| Dayglass | Sunlight, kept | `ore/Sunglass` | The lamp (`shine`, `near`), the set (`mend`, `struck`), arrows, rounds and flasks (`burst`, `spark`) |
| Nightglass | Only there in the dark | `ore/Unlit` | Mobs' targeting, `nights/Nights.fair` (`hidden`), `client/ore/NightglassModel` |
| Ballast | Weight | `ore/Weight` | The block (`drag`), the set and the boots (`rooted`, `slam`), the hammer |

## Where things are

| Piece | Class or file |
| --- | --- |
| Registry | `ore/OreItems` (ores, metals, blocks, armour, cores), `ore/OreGear` (pads, ammunition, hammer, panel, syringes, flasks) |
| Who has an ore's gift | `ore/Gifts.has(player, Gift)`: a whole set, or its core in a charged Eclipse Chestplate. The one question |
| What the Synthesis Station makes | `ore/Brews.all()`: the station, its screen and JEI all read this list. A new brew is one line there |
| What a syringe or a flask does | `ore/DoseItem.Dose`, `ore/Flasks.Kind`; the flasks are drawn by `client/effects/setpiece/FlaskArt` |
| What towns pay | `ore/OreTrade`, called by `town/Shops` and `village/Markets` |
| Fallfinder, Sky Shield | `helix/MeteorRadar`, `helix/MeteorDeflector` on `helix/CellMachine` (battery, cell, Range Upgrades, preview); the dome is `client/effects/setpiece/SkyArt` |
| Where the ores lie | `worldgen/{configured,placed}_feature/*_ore.json`, `neoforge/biome_modifier/`, each behind `in_dimension` (the new world, or its Nether) |
| Armour | Boxes in `client/ore/OreArmourModels`; textures `tools/generate-ore-armour-textures.py`, which reads the boxes from the Java |
| Other textures | `tools/generate-ore-textures.py`, `tools/generate-ore-gear-textures.py` |
| Photographs | `tools/new-ores-preview.init.gradle` ([previews.md](previews.md)) |
| Tests | `ore/OreGroundGameTests`, `OreGiftGameTests`, `OreGearGameTests`, `ReworkedGameTests` (`tools/test.py ore`) |

**Changed what an ore's item does, its name, or where it is found?** Then Peter's answers at his shop
(`reborn/PeterLand`, [reborn.md](reborn.md)), its JEI page, its tooltip and `docs/new-ores.md` change with it.

**Nobody in the game knows a flare is coming** until the countdown, and JEI is in the game: no item name, tooltip or JEI page
says "flare". They say "when the sun is too strong", "when the power falters". (These notes and `docs/` may say it.)

## Reusable patterns

- **A core that is no ore's** (`Gift.INHERITANCE`, `Gift.RINGFIRE`) has no armour set, so `Gifts.has` finds it in a chestplate only. What Ringfire does is
  not a gift at all but another kind of Totality, so `helix/Totality.ring` asks `Gifts.core` when the key is pressed and puts the ring out if the core changes.
- **`stepOn` never fires on a thin block.** The game looks 0.2 below the feet for the block stood on, so a pad 2 pixels high
  was never stepped on and the Launch Pad did nothing. Use `entityInside`, which fires for anything whose box is in the block's
  space (`LaunchPadBlock`).
- **A player is thrown by their own client.** Player motion is the client's: the pad moves the local player on the client
  (`moves`), everything else on the server, and the server only spares the fall. The same split as Aerolite's lift.
- **A death can be soaked before `LivingDeathEvent`.** The Eclipse armour spends its Corona on the killing blow, so a core that
  asks at death "is the chestplate charged?" always hears no. `Inheritance` notes who was charged at the *start* of the blow
  (`LivingIncomingDamageEvent`, highest priority) and asks that note at the death.
- **Test a death with a real player** (`new NewHero(h, power, level, true)`): a fake player never fires `LivingDeathEvent`.
- **A block that looks like another** (`HiddenCacheBlock`) keeps every client type out of the block entity: the block entity
  only says which state it copies (`mimic()`), and the client model reads it in `getModelData`. A `ModelProperty` in the block
  entity loaded a client class on a dedicated server. For hoppers and pipes to find nothing it is a `WorldlyContainer` with no
  slots on any side; not offering an item handler isn't enough, because a hopper falls back to `Container`.
- **An ore that hides by light** needs no tick: the game rebuilds a chunk section whenever its light changes, so a model that
  asks the light beside each face (`NightglassModel`) is right as soon as a torch goes in or out. Any sky light hides it too, so
  photograph it in a closed room, not at midnight.
- **A repeating set piece replaces itself.** A shield left showing its dome sends it again before the last fades. The client
  takes the old one away when the new one comes (`SetPieceClient.add`): an old small dome used to stand inside the new wide one
  after an upgrade.
- **Move the clock, then wait a second.** The client hears the time once every 20 ticks, so a preview that sets noon and shoots at
  once is dark (`NewOresPreview.hour`).
- **A machine in both worlds asks which world it is in, not whether an event is on** (`NewWorld.is(level)`): the Fallfinder
  listens for meteors in the old one and for fallen light, falling buildings and the ship in the new.
