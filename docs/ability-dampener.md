# The Ability Dampener, the Nullifier and the Longshot

Primatech hardware that switches powers off. Both run on **Forge Energy (RF/FE)**, the energy every
tech mod shares: Mekanism, Thermal, Powah, Flux Networks, Create Crafts & Additions and the rest. Heroes Evolved
makes none of its own, so plug them into whatever powers your base. An Electrokinetic's lightning also charges the
projector (Chain Lightning, Live Current, Storm Surge), as it does any machine, though a bolt is less than a tick of
an 8-block field: a Dampener needs a real supply.

## The Ability Dampener (block)

A slate-grey pylon. While it has power it holds a sphere round itself in which **no power works**: abilities,
sustained powers (flight, a held stream) and passives that follow the usual rules all stop the moment someone steps in,
and start again when they step out. It reaches through walls, like the Company's Suppressor (but not through a [force field](force-field.md)). It affects everyone,
including whoever built it.

| | |
| --- | --- |
| Radius | 4, 8 (default), 12 or 16 blocks; 24, 32 and 48 with [Range Upgrades](#range-upgrades) |
| Upkeep | 2,000, 5,000, 10,000 or 20,000 FE a tick at 4, 8, 12 or 16 blocks (the upgraded radii cost far more: below) |
| Battery | 10,000,000 FE, 20,000,000 more for each Range Upgrade. Takes up to 1,000,000 FE and gives up to 24,000 FE per transfer |
| Spin-up | One second from off to a full field. The dome grows over it; powers still work until it is full |
| Corona | A charged **Corona Cell** ([helixite.md](helixite.md)): 1 Corona a minute the field holds. Without one, no field |

- **Use** with a Corona Cell: put it in (the old cell comes back to you).
- **Use** with a Range Upgrade: fit it (up to three).
- **Use** (empty hand): open its screen. **-** and **+** set the radius, **ON/OFF** switches it, the cell and the upgrades have
  slots, and it shows the field, what it costs and what it is waiting for.
- **Sneak and use** (empty hand): switch it off or on.
- **A redstone signal** switches it off while it lasts (wire it to a lever, a door, a daylight sensor...).
- **A comparator** reads how full its battery is.
- **Broken**, it keeps its stored charge in the item.
- Inside the field you see a faint slate lattice over the sphere and rings sliding in across the ground toward the
  pylon. Crossing the edge tells you so ("The air goes dead..."). The pylon's own emitter pulses while the field holds.
- **Broken**, it drops its cell.

**It is built to need a real power plant.** A field that switches every power off costs as much as a big machine: the
battery is a buffer, not a tank, so plan on feeding it continuously from generators or a reactor through cables.

| Radius | Upkeep | A full battery (10,000,000 FE) lasts |
| --- | --- | --- |
| 4 blocks | 2,000 FE/t | about 4 minutes |
| 8 blocks | 5,000 FE/t | 100 seconds |
| 12 blocks | 10,000 FE/t | 50 seconds |
| 16 blocks | 20,000 FE/t | 25 seconds |

A Company raid's pylon is the Company's own kit: it runs on the charge it is set down with, at a far lower rate, and
needs no Corona Cell. It holds none, turns away a cell or a Range Upgrade you use on it, and breaks into an empty pylon.

The same dead air fills the domes over two of the pillars in the End ([the-living-seal.md](the-living-seal.md#the-crystals)),
where there is no pylon to break: those come down when the Sealbound inside them are dead.

Craft it at a crafting table:

```
I K I     I = iron ingot          K = Helix Coil
A R A     A = amethyst shard      R = block of redstone
I B I     B = block of copper
```

### Range Upgrades

A Dampener reaches 16 blocks on its own. Each **Range Upgrade** (the same one a Fallfinder and a Sky Shield take) you use on it opens one more step on its
radius and adds 20,000,000 FE to its battery; it takes three. The big fields need a big reactor behind them:

| Upgrades fitted | Opens | Upkeep | Corona | Battery | A full battery lasts |
| --- | --- | --- | --- | --- | --- |
| 1 | 24 blocks | 60,000 FE/t | 2 a minute | 30,000,000 FE | 25 seconds |
| 2 | 32 blocks | 150,000 FE/t | 3 a minute | 50,000,000 FE | about 17 seconds |
| 3 | 48 blocks | 500,000 FE/t | 4 a minute | 70,000,000 FE | 7 seconds |

The small radii keep their own costs, so a fitted Dampener can still run at 8 blocks for 5,000 FE/t. Stepping up to a dearer
radius partway through a minute starts a new minute at the new Corona rate. Fitted upgrades can't be taken out; they
stay with the Dampener when you break it, along with its charge. Its status line, its tooltip and Jade show how many it
has.

```
S A S     S = Helixite Shard      A = amethyst shard
K R K     K = Helix Coil          R = block of redstone
S A S
```

### Beating one

- **Cut its power**, take its cell, or put a redstone signal on it.
- **An EMP** (Induced Radioactivity's EMP, Electrokinesis's Blackout, an EMP grenade) drains its battery and stalls
  it: the field drops at once and stays down while the pulse lasts.
- **Break it.** It needs an iron pickaxe.
- Stand outside the radius. Powers aimed into the field from outside still work; only the people inside lose theirs.

## The Nullifier (TaCZ gun)

A Primatech pistol (TaCZ's Desert Eagle frame, repainted slate with a pale battery cell) that fires **dampener
rounds**. Whoever a round hits loses their power for **8 seconds**, a player or anything else alike (a gifted mob, a
renegade, Sylar): a renegade beaten past its phase line meanwhile stays switched off. A second hit
refreshes the time, it doesn't stack. Milk doesn't wash it out. A round that does land on Sylar cuts short his windup and leaves him
only his hands (no move from his cases) until it wears off. It switches off all of a gifted mob's power, a renegade's
too (its windup, holds and flurries), and a villager in a meltdown cools at once. A gifted mob shows it: its crown greys
and stops turning, its arms hang, and you're told its power goes quiet. A renegade's ward is torn away outright, and a
gifted evoker or illusioner can't cast its own spells while it lasts. An Empathic Mimic
finds nothing to copy in a dampened body.

**Sylar stops its rounds,** and the Longshot's, as he stops every bullet: in all of his fights one reaches him only in the
few openings listed in [sylar.md](volume-one/sylar.md). An Ability Dampener's field still works on him.

It does almost no damage (2). It is for shutting a power off, not for killing.

| | |
| --- | --- |
| Magazine | 6 rounds, semi-automatic |
| Range | about 90 blocks |
| Battery | 24 rounds, 4,000 FE each (96,000 FE full) |

## The Longshot (TaCZ sniper rifle)

The Nullifier as a sniper rifle: a bolt-action Primatech rifle (TaCZ's AWP frame, repainted the same slate with a pale
battery cell) with a **built-in scope** (4.5×, or 10× when you switch zoom with TaCZ's zoom key). It fires the same
**dampener rounds**, and a hit does exactly what a Nullifier round does: the power goes quiet for 8 seconds on anyone, a
meltdown cools, a renegade's power stops. It reaches far enough to stop a gifted mob or a
meltdown before you are in its reach.

| | |
| --- | --- |
| Magazine | 4 rounds, bolt-action (work the bolt after each shot, as with any TaCZ bolt rifle) |
| Range | about 300 blocks |
| Damage | 4 (it is still not for killing) |
| Battery | 12 rounds, 8,000 FE each (96,000 FE full: the same battery as the pistol, holding heavier rounds) |

Aim down the scope for an accurate shot: from the hip it scatters. Its shot draws a heavier trace than the pistol's, with
a longer wake of closing rings. It is charged in every way the Nullifier is (below), and its tooltip shows its battery.

Craft it at TaCZ's gun smith table, *Sniper* tab: 24 iron, 12 copper, 8 amethyst shards, a Block of Helixite, two
Helix Coils and a spyglass.

### Noah's Nullifier

One waits in the stasis bunker: Noah Bennet's, signed out of the Company years before the Last Day and never signed
back in. It is in the floor safe under the trapdoor by his cot, down the hatch in the airlock's security booth (the
maintenance room), with **one magazine (6 rounds) left in its battery** and his note *If One Wakes Wrong*. In a world
too shallow for the maintenance room, or a bunker built before the safe, it is in the security chest in the airlock
or Noah's strongbox. There is one per world: whoever takes it keeps it. Claire found it and left it there for you
(her Day 2902, in the ruins).

### Charging it

This is the same for the Longshot.

The Nullifier isn't loaded with ammunition items: **its rounds are made from the energy in its own battery**, and a
reload pulls them out of the battery (the HUD counts them). Dampener rounds can't be crafted. To charge it:

- **Use an Ability Dampener with it** (with a gun in hand, use TaCZ's *Interact With Gun* key, **O** by default):
  up to six rounds a use, taken from the projector's battery.
- **Sneak and use any other FE machine or battery** with it (Interact key while sneaking): it drinks what it can.
- **Put it in any RF charger**: a Mekanism chargepad or energy cube, a Flux Point, a Powah energizer... The gun is a
  Forge Energy item to every mod.

Its tooltip shows the battery. An EMP drains it, as it drains any battery a foe carries.

Craft it at TaCZ's gun smith table, *Pistol* tab: 16 iron, 8 copper, 6 amethyst shards, a Block of Helixite and a
Helix Coil.

## For builders and modders

- `dampener/Dampening.dampened(entity)` is the one question: inside a live field, or struck by a round. `PowerRules`
  asks it for players; Sylar and `MimicryService.imprintOf` ask it too.
- `dampener/AbilityDampenerBlockEntity` holds the battery (exposed on every side through NeoForge's
  `Capabilities.EnergyStorage.BLOCK`) and pays the upkeep each tick. The field is live only while it has paid this tick
  or the last, so a stall (an EMP) drops it with no extra bookkeeping.
- `dampener/Nullifier` is the battery of both guns (`Nullifier.spec(stack)` says which, from
  `DampenerGeometry.PISTOL` or `SNIPER`). It uses TaCZ's own internal reserve ("dummy ammo") as the store of
  rounds, so TaCZ reloads from it; part-made rounds are kept in the stack's custom data. The gun's Forge Energy
  capability is registered on TaCZ's gun item and answers only for the Nullifier.
- Numbers live in `dampener/DampenerGeometry`; the guns' handling in
  `data/heroesevolved/data/guns/dampener_gun_data.json` and `dampener_sniper_data.json` (the Longshot's built-in scope
  is its `builtin_attachments`). TaCZ sends every bullet off at twice the speed in its gun's file (`GlobalBulletSpeedModifier` in
  its config, 2 unless a server changes it), so rounds fly about twice as far as `RANGE` and `SNIPER_RANGE`, which are how
  long the drawn trace is.
- `DampenerArt` draws the field, the shot, the hit, a dampened body's collar and the gun charging.
- Textures: `py -3 tools/generate-machines.py` (the machine), `py -3 tools/generate-item-icons.py` (its round, the cuffs and the
  range upgrade), `java tools/GenerateDampenerTextures.java` (the effect's icon) and `java tools/GenerateWeaponTextures.java`
  (the guns).
- Tests: `DampenerGameTests` (a real shot dampens a pig and cools a villager in a meltdown; a real scoped Longshot shot
  dampens a pig 100 blocks away where the pistol's rounds fall short) and
  `GiftedMobGameTests.aDampenedRenegadesPowerStopsAllAtOnce`. Photographs (`uitest/DampenerPreview`, saved to
  `build/dampener-preview/screenshots/`; the last three are the meltdown cooled):

```bash
./gradlew runClient --init-script tools/dampener-preview.init.gradle
```
