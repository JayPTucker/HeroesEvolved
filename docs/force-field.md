# Force fields

A force field is a wall of still air that nothing goes through. You see it as thin lines of light, like sand on a ringing
plate, sliding slowly from one pattern to the next. There are two kinds:

- **[Your own](#the-force-field-generator-block)**, round a generator you craft and feed with power.
- **[The two in Volume Two's story](#the-walls-in-the-story)**, round the Halcyon Drift and round Noonday.

**Only one thing breaks either:** [True Blue](volume-one/combos.md#true-blue), the beam Aurora and Sunborn make together. No other
power, weapon, explosion or machine so much as marks it.

## What stops at it

| | |
| --- | --- |
| **People** | Whoever it doesn't let in is put back where they stood, however they got there: on foot, flying, blinking, through a breach, with a pearl, or by digging. It is as shut overhead and underground as it is in front of you |
| **Shots, blows, blasts and powers** | They stop at it **from both sides**, however fast or big: a cannon shell, a nuke. You can't shoot out of your own wall either |
| **Spells, effects, lightning and other mods' tricks** | Nobody inside is found, hurt, slowed, pulled or shoved by anything done outside, and nothing is called up in there |
| **Whatever switches powers off** | An [Ability Dampener](ability-dampener.md), a Suppressor, the Haitian's necklace or [Eclipse armor](protective-suits.md) quiets powers on its own side of the wall only |
| **Hands** | You can't open, use, place or break anything on the far side of it |
| **Machines** | Outside a generator's wall, no drill, saw or arm breaks anything inside it, and nothing at all breaks the generator but its own people's hands |
| **Items and experience** | What lies about stays on the side it lies on. No magnet draws it through |
| **Monsters, animals, minecarts, falling blocks, TNT, water and lava** | All stop at a generator's wall. (The story's walls let their own creatures through) |

Pipes, cables and redstone still work through a wall, and a machine can still set a plain block down inside. A long arm of
[Create](https://modrinth.com/mod/create)'s may be seen to sweep through, but it touches nobody and breaks nothing in there, and no fan blows through. A storm's own
lightning can still strike inside: the sky is nobody's. And a nuke outside can leave the whole land radioactive, your side of the
wall included.

**Nobody is ever trapped.** Whoever is inside can always walk out, and whoever was inside when it shut may stay.

## The Force Field Generator (block)

It runs on **Forge Energy (RF/FE)**, from any mod: run a cable to any side. It works only in the new world.

| Level | Wall stands | Skins | Power | Down after it is broken | Coils to get there | It also |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 8 blocks out | 1 | 1,000 FE/t | 10 minutes | | |
| 2 | 14 blocks out | 2 | 4,000 FE/t | 8 minutes | 1 | Lets no monster appear inside |
| 3 | 20 blocks out | 3 | 10,000 FE/t | 6 minutes | 2 | Keeps the [Endborn](the-new-world.md) off you at night, as a town's lamps do |
| 4 | 28 blocks out | 4 | 25,000 FE/t | 4 minutes | 4 | |
| 5 | 36 blocks out | 5 | 60,000 FE/t | 2 minutes | 8 | |

- **A better one may stand closer.** Choose any distance up to its own level's, and pay only for that distance. It keeps all its
  skins: a level 5 wall 8 blocks out is five skins thick for 1,000 FE a tick.
- **Each skin is one more for the beam to burn through,** a little over half a second each. One whole True Blue goes through
  five, if the Aurora keeps it on the wall. What is left when it stops grows back, ten seconds a skin.
- **Its battery** holds 10,000,000 FE, and 10,000,000 more for each level after the first. It gives nothing back.
- **It keeps its level and its charge** when you pick it up. If its wall has just been broken, it keeps that too: setting it down
  again doesn't bring the wall back any sooner.

### Using it

- **Use it** (empty hand): its page. How far out the wall stands, who it lets in, on or off, how long the battery lasts, and the
  next level.
- **Use a Field Coil on it:** the next level, if you have all the coils that one takes. The page does the same.
- **A redstone signal** holds the wall down while it lasts. **A comparator** reads the battery.

### Who it lets in

- **You, your [team](teams.md) and your pets,** and what any of you ride or lead.
- **Villagers and travelling traders,** and Peter and Claire.
- **Anyone whose bed is inside.** Nobody can be walled out of their own home.
- **Any player,** if you say so on its page. Monsters, shots and blasts still stop.

Nobody else can break the generator or change it while its wall stands.

### Where it can't stand

It says why when you use it: over or near a quest place or a sealed dungeon, near a relay station, over the first town, round a
village's bell, or touching the wall of somebody who isn't on your team.

It is a wall, not a claim. While it is down, or out of power, it protects nothing.

### Crafting

```
Force Field Generator            Field Coil
A K A   A = Aerolite Ingot       H A H   H = Helixite Shard
H R H   H = Helixite Glass       K R K   A = Aerolite Ingot
O B O   K = Helix Coil           H A H   K = Helix Coil
        R = block of redstone            R = block of redstone
        O = obsidian
        B = block of copper
```

All five levels take 15 Field Coils.

## The walls in the story

Two places in [Volume Two's first chapter](the-new-world.md#what-to-do-next) take Aurora and Sunborn, and a wall stands round each
until those two have been there:

| Wall | Colour | Skins |
| --- | --- | --- |
| **The Halcyon Drift** | Violet | 2 |
| **Noonday** | Amber | 4 |

1. **Without both of them** nobody gets in. It tells you whose powers it takes.
2. **With both of them there,** it still stands until they tear it down with True Blue. At these walls they can do it at **any Power
   Level**, on a team together or not, and the wall says how. Afterwards they can do it again in 15 seconds, not three minutes.
3. **Once torn, it never has to be torn again.** It opens by itself while both of them are within 48 blocks, and shuts when one
   leaves or dies. Whoever is inside stays, and can walk out.
4. **When the story has moved on** the wall is gone, and anybody may go in.

The girders and Guynorman's table have no wall: the girders need only Redshift, and at the table nobody's new power has woken yet.

**If one of them stops playing,** the group isn't stuck. An admin can give that power to somebody else (**Move their power**), or turn on
**Let anyone past without the team**: then the wall opens to whoever is there, while nobody on the server has the missing power
([admin-menu.md](admin-menu.md#moving-a-power)).

## For server admins

The admin menu's World page has **Force fields**: what stands and whose it is, a generator and its coils for a player, or a full level 5
one, any player's wall brought down as if the beam had broken it, and every broken wall allowed up again. The two story walls can be
torn or made whole there and on the Story page. From chat: `/heroesevolved fields status`, `give [player]`, `full [player]`,
`down [player]`, `alldown`, `mend`, `ship`, `noonday`.

A player in Creative walks through any wall, and can change or remove any generator.
