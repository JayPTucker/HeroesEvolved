# Powers and machines (Forge Energy, Mekanism, Thermal, Create)

Powers that work with electricity reach real machines, not only redstone. Nothing here depends on
another mod: Heroes Evolved talks to machines through NeoForge's own **Forge Energy** capability (FE, the
same thing RF/"redstone flux" became), so it works with Mekanism, Thermal Expansion, Powah, Flux Networks,
Immersive Engineering, Create Crafts & Additions and any other mod whose blocks store FE. Create's kinetic
blocks run on rotation instead of electricity, so they get their own handling.

The code is `grid/GridDisruption.java`. Two small mixins do the rest: `BlockEntityStallMixin` skips the
tick of a machine inside a pulse, and `CreateKineticSeizeMixin` makes a Create block inside a pulse report
zero speed. The Create mixin is `@Pseudo` with `require = 0`, so it does nothing when Create is not installed.

## What counts as a machine

- Any block entity that exposes the Forge Energy capability on any side (batteries, cables, generators,
  machines).
- Any Create kinetic block entity (shafts, gearboxes, belts, presses, mixers, drills, fans...). It is found
  by class name, so Create is never needed to build or run this mod.

Plain blocks, inventories and anything without stored energy are never touched.

## Electromagnetic pulses

**Radiation's Electromagnetic Pulse** (12 blocks, 24 held in a moment; 5 s, 8 with Dead Zone) and **Electrokinesis's Blackout** (20 blocks, 12 s)
open a field. While it lasts:

| Inside the field | What happens |
| --- | --- |
| Redstone | Puts out no signal (unchanged from before). Lamps go dark, pistons drop, circuits stop. |
| FE storage | Drained, up to `maxDrainPerMachine` (250,000 FE by default) per machine. Generators that refill are drained again every half second. The drained energy is destroyed. |
| FE machines | Stop ticking, so consumers that refuse extraction (most processing machines) still stop working. They wake exactly as they were when the field ends: nothing is replaced and no block data is changed. |
| Create | Shafts, belts and machines read zero speed: presses stop pressing, belts stop moving, and the shafts visibly stop turning for nearby players. They spin back up when the field ends. |
| Carried items | Energy-holding items (jetpacks, powered armor, energy tools) carried by hostile creatures, and by players you could harm under the server's PvP rules, are drained. Your own and your allies' gear is safe. |

Up to 24 affected machines short out visibly (crawling arcs, sparks, a puff of smoke) when a pulse hits,
and a few keep sparking while they are dead.

## Our own machines

Heroes Evolved's machines (Centrifuge, Synthesis Station, Suit Fabricator, Ability Dampener, Fallfinder, Sky
Shield, Cryochamber) take FE like any other and also burn a charged **Corona Cell**; the mod makes no FE of its own. Their
numbers, and how to charge cells under an Eclipse: [helixite.md](helixite.md).

| Machine | What it is for |
| --- | --- |
| **Suit Fabricator** | Makes every piece of our armour, lines any armour with lead, and repairs anything with one ingot ([protective-suits.md](protective-suits.md#the-suit-fabricator)) |
| **Centrifuge** | Spins raw metal into two ingots, enchantments onto a book, sand, gravel and ash into finds, and blood for the Formula (below) |
| **Synthesis Station** | Brews flasks, doses and the Formula, and grows ore ([new-ores.md](new-ores.md#the-synthesis-station), [formula.md](formula.md)) |
| **Cryochamber** | A respawn point, and with power a healing pod ([how it works](volume-one/the-bunker.md#the-cryochamber)) |
| **Ability Dampener** | No powers inside its field ([ability-dampener.md](ability-dampener.md)) |
| **Fallfinder** | Points to whatever is falling, or fell, near you ([new-ores.md](new-ores.md#older-things-with-a-new-job)) |
| **Sky Shield** | A dome that shoots down falling stars, takes lightning and keeps the heat off ([new-ores.md](new-ores.md#older-things-with-a-new-job)) |

### Their screens

Use a machine with an empty hand to open its screen. All six share one layout: what the machine does at the top, one line
under it that says what it is doing or what it is waiting for, your inventory, and on the right the RF gauge, the Corona
gauge and the slot for a Corona Cell. Point at a gauge to read its numbers and what a job costs.

- **Suit Fabricator:** a tab for each set, one for linings and one for repairs, with you standing in the window wearing it.
- **Centrifuge:** the rotor, with what goes in on the left and four places for what comes out on the right.
- **Synthesis Station:** three vials, what goes in them on top, and the column that fills as it brews.
- **Ability Dampener:** its rings seen from above. **-** and **+** change the radius, **ON/OFF** switches it, and up to three
  Range Upgrades fit in the slots.
- **Fallfinder:** a dish with a mark for each thing it hears, and a list of what each is, how far and which way.
- **Sky Shield:** its dome from the side, how far it covers, how many more shots its power is good for, and **SHOW**, which
  draws the dome in the world for everyone near.

### The Centrifuge

| Goes in | Comes out |
| --- | --- |
| A raw metal, from any mod | Two ingots |
| Something enchanted, and a **Book** beside it | An Enchanted Book with every enchantment it had, and the thing itself, plain and undamaged by it. Curses stay where they are |
| 8 **sand** | One of: 6 gold nuggets (52%), 9 iron nuggets (30%), 3 quartz (12%), a Dayglass Shard (6%) |
| 8 **gravel** | One of: 9 iron nuggets (50%), 3 raw copper (28%), a Raw Polarite (17%), a Nightglass Shard (5%) |
| 8 **ash** | One of: 9 gold nuggets (40%), 2 raw lead (34%), 2 Raw Polarite (20%), a Helixite Shard (6%) |
| A **Regenerative Blood Sample** | An Isolated Catalyst, for the Formula ([formula.md](formula.md)) |

The new world's relay masts take FE too, 400,000 each and no Corona, before they can be turned
([the-director.md](the-director.md#the-masts)).

## Lightning charges machines

Electrokinesis's lightning pushes power *into* anything that stores FE:

| Action | Charge |
| --- | --- |
| Chain Lightning, tapped at a machine | 4,000 FE (`lightningCharge`) |
| Live Current held on a machine | 2,000 FE five times a second (10,000 FE/s) |
| Thunderstrike landing on one | 40,000 FE |

Lightning landing within 2½ blocks of someone in Eclipse armour (the caster, a friend or an armour stand) also tops the
armour's Corona up to half of each piece: 3 for a bolt, 1 for each Live Current pulse, 15 for a Thunderstrike
([protective-suits.md](protective-suits.md), "The Eclipse armour").

**The other way round:** sneak and throw Chain Lightning at a cell, a cube or a machine and it joins your line. Closing the circuit
pours it in: every 10,000 FE hits like one more foe, up to 40,000 FE a time. Dead Short while sneaking drinks foes' powered suits
flat as well (players' only where PvP is on). See [Electrokinesis](electrokinesis.md#off-the-mains).

A machine inside an active pulse takes no charge: the field eats the current.

## Electrokinesis's Kill Switch

- **Kill Switch** (Electrokinesis's tree, a skill with a key of its own): point at a powered machine (FE or Create) up to 24
  blocks away and it shuts down for five seconds, then wakes as it was. An Ability Dampener's projector is a machine too: kill it from outside
  its field and the field drops until it wakes.
- **Remote Hand** works the controls a machine room is built from: tap Chain Lightning at a lever, button, door,
  trapdoor, gate or copper bulb, or at a conductor (any metal that carries current, see
  [Electrokinesis](electrokinesis.md)) to reach every control it touches.

## Protection and limits

Every drained or stopped machine passes the same claim/protection check as block edits
(`WorldMutationPolicy`), so claim mods and spawn protection keep a base safe. Charging only needs the
normal interaction permission. Pulses never place, break or replace blocks and never open inventories.
Bounds: 128 machines per pulse, 32 fields at once, 64 single-machine shutdowns, drains capped per machine.

## Server settings

`config/heroesevolved-common.toml`, section `[grid]`:

| Key | Default | Meaning |
| --- | --- | --- |
| `affectMachines` | `true` | Pulses drain and stop FE machines; lightning charges them. |
| `affectCreate` | `true` | Pulses seize Create's kinetic blocks. |
| `affectCarriedItems` | `true` | Pulses drain energy items carried by enemies. |
| `maxDrainPerMachine` | `250000` | Most FE one pulse takes from a single machine. |
| `lightningCharge` | `4000` | FE per Chain Lightning bolt; the other numbers above scale from it. `0` turns charging off. |

## Testing

`src/gametest/java/com/jayptucker/heroesevolved/grid/GridGameTests.java` gives furnaces, barrels and
compasses a real Forge Energy capability **in the test world only** (`TestMachines`) and checks draining,
the per-machine cap, stalling and waking, lightning charging, carried items, the Kill Switch and
redstone. Create's seizing is not covered by automated tests (Create is not a dependency); try it in a
dev instance with Create installed.
