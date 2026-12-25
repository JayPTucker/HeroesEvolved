# New ores, and a use for everything

Four ores are in the ground of the new world, its caves and its Nether, and nowhere else. Each does something nothing else
can, makes a set of armour, and makes a core for the Eclipse Chestplate. Aerolite, the new End's, has [its own page](aerolite.md).

**Ores only appear in land made after they were added.** Land somebody has already walked through has none.

## Where each is found

| Ore | Ids | Where | Height | Tool |
| --- | --- | --- | --- | --- |
| **Polarite** | `polarite_ore`, `raw_polarite`, `polarite_ingot`, `polarite_block` | Inside mountains | Y 0 to 200, most round Y 90 | Iron pickaxe |
| **Dayglass** | `dayglass_ore`, `dayglass_shard` | Desert sand, on and just under the surface. More of it forms once the flare's countdown is running | The surface | Iron shovel |
| **Nightglass** | `nightglass_ore`, `nightglass_shard` | The deepest caves. In any light it looks like plain deepslate: put your torch out and it shines | Y -64 to -24 | Iron pickaxe |
| **Ballast** | `ballast_ore`, `raw_ballast`, `ballast_ingot`, `ballast_block` | The new world's Nether, in netherrack | Y 8 to 60 | Diamond pickaxe |

## What each makes

| Thing | Id | Made of | What it does |
| --- | --- | --- | --- |
| **Block of Polarite** | `polarite_block` | 9 ingots | Machines, redstone and Create shafts within 12 blocks keep running when the sun makes power falter |
| **Polarite Magnet** | `polarite_magnet` | Ingots, an iron ingot, redstone | Use it to switch it on: dropped items and experience within 8 blocks come to you |
| **Daylight Lamp** | `daylight_lamp` | A Helixite Lamp, Dayglass, Leaded Glass | Real sunlight: burns the undead within 12 blocks, grows crops within 7, and Endborn won't come within 24 |
| **One-Way Glass** | `one_way_glass` | Glass, Nightglass | Dark on the side facing whoever places it, clear from every other side |
| **Block of Ballast** | `ballast_block` | 9 ingots | Falls like an anvil. Drags hostile flyers above it down, and nobody within 5 blocks is knocked back |
| **Counterweight Boots** | `counterweight_boots` | Aerolite Boots and a Ballast Ingot | As light as Aerolite, until you hold Sneak: then you drop like a stone and slam the ground |

## Armour

| Set | Ids | Made of | The full set |
| --- | --- | --- | --- |
| **Polarite** | `polarite_helmet`, `_chestplate`, `_leggings`, `_boots` | Ingots, on a crafting table | Arrows and other shots bend away from you, and dropped items fly to you |
| **Dayglass** | `dayglass_helmet` and the rest | A diamond piece and Dayglass at a smithing table | Undead that hit you burn. In sunlight it heals you and mends itself |
| **Nightglass** | `nightglass_helmet` and the rest | A diamond piece and Nightglass at a smithing table | In the dark, monsters and Endborn can't see you |
| **Ballast** | `ballast_helmet` and the rest | A netherite piece and a Ballast Ingot at a smithing table | Nothing knocks you back, and landing from a height slams everything round you |

## New names

| Id (unchanged) | Was | Is |
| --- | --- | --- |
| `meteor_radar` | Meteor Radar | **Fallfinder** |
| `meteor_deflector` | Meteor Deflector | **Sky Shield** |
| `dampener_range_upgrade` | Dampener Range Upgrade | **Range Upgrade** (fits the Dampener, the Fallfinder and the Sky Shield) |
| `eclipse_helm`, `_cuirass`, `_greaves`, `_sabatons` | Eclipse Helm, Cuirass, Greaves, Sabatons | **Eclipse Helmet, Chestplate, Leggings, Boots** |
| `velocity_cowl`, `_suit`, `_leggings`, `_boots` | Velocity Cowl, Suit, Leggings, Boots | **Velocity Helmet, Chestplate, Leggings, Boots** |
| `radiation_hood`, `_coat`, `_trousers`, `_boots` | Radiation Hood, Coat, Trousers, Boots | **Radiation Helmet, Chestplate, Leggings, Boots** |
