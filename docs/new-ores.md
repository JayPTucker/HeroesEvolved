# New ores, and a use for everything

Four ores are in the ground of the new world, its caves and its Nether, and nowhere else. Each does something nothing else
can, makes a set of armour, and makes a core for the Eclipse Chestplate. Aerolite, the new End's, has [its own page](aerolite.md).

**Ores only appear in land made after they were added.** Land somebody has already walked through has none.

## Where each is found

| Ore | Ids | Where | Height | Tool |
| --- | --- | --- | --- | --- |
| **Polarite** | `polarite_ore`, `raw_polarite`, `polarite_ingot`, `polarite_block` | Inside mountains | Y 0 to 200, most round Y 90 | Iron pickaxe |
| **Dayglass** | `dayglass_ore`, `dayglass_shard` | Desert sand, on and just under the surface. More of it forms in the flare's heat | The surface | Iron shovel |
| **Nightglass** | `nightglass_ore`, `nightglass_shard` | The deepest caves. In any light it looks like plain deepslate: put your torch out and it shines | Y -64 to -24 | Iron pickaxe |
| **Ballast** | `ballast_ore`, `raw_ballast`, `ballast_ingot`, `ballast_block` | The new world's Nether, in netherrack | Y 8 to 60 | Diamond pickaxe |

Any of them can be spun in the **Centrifuge** (two ingots from one raw metal, any mod's) or grown at the **Synthesis
Station** (below). Fortune works on all four, and Silk Touch takes the ore whole.

## What each makes

| Thing | Id | Made of | What it does |
| --- | --- | --- | --- |
| **Block of Polarite** | `polarite_block` | 9 ingots | Machines, redstone and Create shafts within 12 blocks keep running when the sun makes power falter, or when a pulse or a Polarite Flask goes off |
| **Polarite Magnet** | `polarite_magnet` | 4 Polarite Ingots, 2 iron ingots, redstone | Use it to switch it on: dropped items and experience within 8 blocks come to you |
| **Launch Pad** (makes 4) | `launch_pad` | 4 Polarite Ingots, 3 iron ingots, a Helix Coil, redstone | Throws whatever steps on it the way it points, about 18 blocks, and the landing doesn't hurt. Up to four in a row, pointing the same way, add up: the last throws you about 60. Hold Sneak to walk over it; a redstone signal switches it off |
| **Daylight Lamp** (makes 2) | `daylight_lamp` | A Helixite Lamp, 4 Dayglass, 4 Leaded Glass | Real sunlight: burns the undead within 12 blocks, grows crops within 7, feeds a Sunborn, and Endborn won't come within 24 |
| **Block of Dayglass** | `dayglass_block` | 9 shards | Bright glass, and in place of a Nether Star in the Synthesis Station's recipe |
| **Dayglass Arrow** (makes 8) | `dayglass_arrow` | A shard, a stick, a feather | Breaks where it lands: the undead and Endborn within 4 blocks burn, and monsters within 10 show through walls |
| **Dayglass Rounds** (makes 2) | `dayglass_rounds` | A shard, 2 copper, gunpowder, an iron ingot | Hold the box in one hand and any gun in the other, and use it: its next 30 shots do 4 more damage to the undead and Endborn and set them alight. A gun holds up to 120 |
| **One-Way Glass** (makes 8) | `one_way_glass` | 8 glass, a Nightglass Shard | Dark on the side facing whoever places it, clear from every other side |
| **Block of Nightglass** | `nightglass_block` | 9 shards | Glass you can see through that no light gets through |
| **Nightglass Panel** (makes 2) | `nightglass_panel` | 4 shards | Use it on a single chest or a barrel: from then on it looks like the wall it stands in. Only you and your team can open it, and hoppers find nothing there. Any panel used on it gives it a fresh look, and isn't used up |
| **Block of Ballast** | `ballast_block` | 9 ingots | Falls like an anvil. Drags hostile flyers above it down, and nobody within 5 blocks is knocked back |
| **Ballast Hammer** | `ballast_hammer` | 5 Ballast Ingots, 2 Girders | A pickaxe as hard as netherite that takes 3 blocks by 3 (hold Sneak for one). Use it with your feet on the ground to slam: every foe within about 4 blocks is hurt and thrown back. Three seconds between slams |

## Armour

Made at the **Suit Fabricator**. A set is as strong as what it is made on: Dayglass and Nightglass as diamond, Ballast as
netherite, Polarite between iron and diamond.

| Set | Ids | Made with | The full set |
| --- | --- | --- | --- |
| **Polarite** | `polarite_helmet`, `_chestplate`, `_leggings`, `_boots` | Polarite Ingots | Half of all shots bend round you, and dropped items fly to you |
| **Dayglass** | `dayglass_helmet` and the rest | The diamond piece and Dayglass | Undead and Endborn that hit you burn. In sunlight, or a Daylight Lamp's, it heals you and mends itself |
| **Nightglass** | `nightglass_helmet` and the rest | The diamond piece and Nightglass | In the dark, monsters and Endborn can't see you, until you hit somebody |
| **Ballast** | `ballast_helmet` and the rest | The netherite piece and Ballast | Nothing knocks you back, and landing from 4 blocks or more slams everything round you |

**Counterweight Boots** (`counterweight_boots`: Aerolite Boots and Ballast) are as light as Aerolite until you hold Sneak:
then you drop like a stone, and slam the ground if you fell 4 blocks or more. On the ground, Sneak plants you.

## Cores for the Eclipse Chestplate

The chestplate has room for one core. Hold a core over it in your inventory and right-click; the old one comes back out.
It works while the chestplate is charged.

| Core | Made of | What it gives |
| --- | --- | --- |
| **Polarite**, **Dayglass**, **Nightglass**, **Ballast Core** | 4 of the ore's ingots or shards, 4 Helixite Shards, an Overcharged Coil | What that ore's whole set does |
| **Ringfire Core** | Ringfire Helixite ([a ring of fire](eclipse.md#a-ring-of-fire) leaves it), 3 Helixite Shards, an Overcharged Coil | The whole set's Totality (**U**) becomes a ring of fire: no power goes quiet, and you and every friend within 16 blocks hit 20% harder, run 10% faster and spend a quarter less. It burns a Corona a second ([protective-suits.md](protective-suits.md#totality)) |
| **Inheritance Core** | Won from Sylar at the End, which is asleep with [Volume One](volume-one/README.md): for now only an admin can give one | One killing blow doesn't kill you: it takes all your Corona instead. Then it rests 10 minutes |

## The Synthesis Station

Until now it made only the Formula, which belongs to the old world. Now it brews three bottles at a time, on RF and a
Corona Cell. The bottles go in the three lower slots, what goes in them on top.

| In the bottle slots | On top | Makes |
| --- | --- | --- |
| Buffered Saline | A Dayglass Shard | 3 **Dayglass Flasks**: thrown, the undead and Endborn within 5 blocks burn, and every monster near shows through walls |
| Buffered Saline | A Nightglass Shard | 3 **Nightglass Flasks**: a cloud of dark for 10 seconds. Monsters lose you and your friends in it until you strike; foes in it go blind |
| Buffered Saline | A Ballast Ingot | 3 **Ballast Flasks**: for 8 seconds, hostile flyers up to 16 blocks above are dragged down and hurt when they land; what walks there wades |
| Buffered Saline | A Polarite Ingot | 3 **Polarite Flasks**: guns, machines and redstone within 6 blocks stop for 7 seconds, yours too, and foes are dragged into a heap for 3 |
| Empty Syringes | Buffered Saline | 3 **Saline Syringes**: heal 1 heart |
| Saline Syringes | Glistering Melon | 3 **Healing Syringes**: 5 hearts at once and a few more over ten seconds |
| Saline Syringes | Glow Berries | 3 **Stamina Syringes**: fill stamina, and half of whatever your power carries |
| Saline Syringes | A Nightglass Shard | 3 **Cooling Syringes**: for 8 minutes heat stays out |
| Saline Syringes | Fallen Light | 3 **Overcharge Shots**: your power's Overcharge is ready at once |
| Saline Syringes | A Bottle o' Enchanting | 3 **Practice Serums**: for 10 minutes your power earns twice the Mastery |
| Saline Syringes | A Golden Apple | 3 **Last Breaths**: for 30 minutes, the next blow that would kill you leaves you on half a heart. After it saves you, no other works for 10 minutes |
| One to three different ingots or shards of the ores | Buffered Saline | Each becomes two, in five minutes |

Use a dose on yourself, or point it at a friend. The Empty Syringe comes back, and a dose that would do nothing isn't
used up. Flasks can be thrown by hand or by a dispenser, and none of them moves or hurts your team.

## What towns pay

A garage in the new world's towns, and the builder's merchant on a market day, trade in the ores. A town **sells** the ore
its own land holds (Dayglass where it is dry, Polarite where it is cold, Nightglass anywhere else) and **buys the other
three**. Each town gives its own price for each, and the prices change every 7 days, so it pays to ask in more than one.
Nobody sells Ballast.

## Older things with a new job

| Thing | What it does now |
| --- | --- |
| **Fallfinder** (the Meteor Radar) | In the new world it calls out fallen light, buildings on their way down from the old world, and something very big and very heavy, within 160 blocks. Each Range Upgrade doubles that, up to 1,280 |
| **Sky Shield** (the Meteor Deflector) | A dome 48 blocks to every side: no lightning strikes under it (each bolt fills its battery), and it keeps the heat off when the sun is too strong. Use it with an empty hand to see the dome. Each Range Upgrade adds 16 blocks, up to 96 |
| **Range Upgrade** | Fits the Ability Dampener, the Fallfinder and the Sky Shield, three in each |
| **Centrifuge** | Two ingots from one raw metal, of any mod |
| **Alarm Beacon** | Watches 48 blocks round it by itself: it turns, sounds and gives a redstone signal when Endborn, monsters with powers, raiders or a boss come. Use it to go round its settings |
| **Worldline Sigil** | In the new world, takes you back to where you last died, whichever of its three worlds that was |
| **Anchor of Return** | Saves you from a fall into the void in either world, not only the old End |
| **Velocity suit** | Every piece makes anybody 5% faster, power or no power |
| **Ash** | Feeds plants, about half as well as bone meal |
| **Block of Lead** | 9 lead ingots, and back |

## New names

| Id (unchanged) | Was | Is |
| --- | --- | --- |
| `meteor_radar` | Meteor Radar | **Fallfinder** |
| `meteor_deflector` | Meteor Deflector | **Sky Shield** |
| `dampener_range_upgrade` | Dampener Range Upgrade | **Range Upgrade** (fits the Dampener, the Fallfinder and the Sky Shield) |
| `eclipse_helm`, `_cuirass`, `_greaves`, `_sabatons` | Eclipse Helm, Cuirass, Greaves, Sabatons | **Eclipse Helmet, Chestplate, Leggings, Boots** |
| `velocity_cowl`, `_suit`, `_leggings`, `_boots` | Velocity Cowl, Suit, Leggings, Boots | **Velocity Helmet, Chestplate, Leggings, Boots** |
| `radiation_hood`, `_coat`, `_trousers`, `_boots` | Radiation Hood, Coat, Trousers, Boots | **Radiation Helmet, Chestplate, Leggings, Boots** |

Every id stayed as it was, so nothing anybody owns or has built is lost.
