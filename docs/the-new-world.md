# The new world

Sylar's black hole doesn't end anything: it leads somewhere. Everyone it takes falls out of the sky of a **new world**,
with their power torn out of them, and pieces of the swallowed End come down after them. This page is what players
see. What is still planned for it (most of the new powers, more relics, finding Claire and Peter) is in [2.0-plan.md](2.0-plan.md).

## Through the hole

The black hole takes everyone in the End when Sylar dies ([the-living-seal.md](the-living-seal.md), "His death and the
black hole"). Inside it, once the island is gone, the eruption film plays. When it ends the screen goes black, and then
you are falling.

| What happens | What you see |
| --- | --- |
| **The fall** | You come out of the new world's sky about 220 blocks up, wrapped in violet light like a falling star, with a long tail behind you and shards of End stone burning off it. You tumble head over heels out of the hole, arms and legs flailing, then settle belly-down and spread wide like a skydiver, the wind shaking your arms and legs, your head up to watch the land; just before the ground you snap upright, feet first, an arm across your face. The camera watches from over your shoulder as the land rushes up, then from the ground as you come in. Anyone near sees your body fall the same way. You can't move while you fall, and nothing can hurt you |
| **The strike** | You hit the ground in a flash and a crater opens round you, and you're thrown flat in it. Your own strike never hurts you |
| **Coming round** | Black, then you're lying on your back in the crater, out cold. Twice your eyes almost open on a slit of light and fall shut again; then they open slowly, blinking up at the sky over the crater's rim, everything swimming out of focus and your head lolling. After about nine seconds you get to your feet, facing the way the first piece of the End will come in. You can't move while you're down, but nothing can hurt you, and the narrator's lines show over your closed eyes. Anyone near sees you lying there. Then you're **dazed** (slowed) for 5 more seconds and **weak** for about 12 |
| **What you lost** | A line in chat tells you your power is gone. You can't be given any of the old twenty again |
| **What you kept** | Everything you carried and wore, your levels of experience and your items. Your ender chest is empty here: what was in it stayed in the old world |
| **Pieces of the End** | A few seconds later the sky splits again and three pieces of the End come down 140 to 420 blocks away, each with its own boom. Each leaves a heap of End stone with **Aerolite** ore in its heart ([aerolite.md](aerolite.md)) |

Narration comes in chat, one line at a time. Nobody in this world has heard of Sylar.

**Where you land.** The first person to fall lands near the middle of the new world; everyone after them lands a
**kilometre or two** from the others, always on land. Finding each other is the first job (the radio helps).

**If you leave while held** in the hole, you cross the moment you log back in. If you leave while falling, the fall
picks up where it was.

## Living there

- **There's no way back.** Nether and End portals here lead to the new world's own Nether and End; nothing leads to the
  old world, and a line in chat says so if something tries.
- **You respawn in the new world:** at your bed or anchor there, or on the ground where you first struck.
- **Its own Nether and End.** A Nether portal built here leads to the new world's Nether, and back. A stronghold's End
  portal leads to its End, an End like the old one but with **no Dragon yet** (that fight comes in a later update).
  Its way back home appears the first time anyone arrives; it leads to your bed in the new world, or where you struck.
  Aerolite ore is found in its End stone.
- **The land is new:** the same kinds of land as the old world, laid out differently. **No villages** and none of the
  old world's ruins are here.
- **Sleeping** moves the day on for everyone, as in the old world.
- **No powers for now.** Everyone in the new world is without one. New powers come in a later update.

## New players

Once the old world's End has been won, someone joining the server for the first time **skips the old world**: they
fall into the new world the same way, with no power and no pieces of the End, and the bunker's awakening never starts
for them.

## For server owners: the new world's config file

The first time the game starts with the mod, it makes `config/heroesevolved-new-world.toml`. It decides how the new
world's ground is made and which mods leave nothing in it, so a mod you plan to remove later can be kept out of the new
world from the start. The server reads it; players never need a copy.

**Set it before anyone crosses.** Changes to the land take effect after a restart, and only for ground nobody has been
near yet: chunks already made keep what they have. Natural spawns and loot follow the file as soon as it changes.

**The land** (`[terrain]`):

| Setting | What it does | Usual |
| --- | --- | --- |
| `seed` | Empty: a seed made from the world's own, so the new world is not the old map again. A whole number: that seed exactly | empty |
| `[terrain.world] terrain` | The shape of the land: `minecraft:overworld`, `minecraft:large_biomes` (biomes four times as wide), `minecraft:amplified` (huge mountains), or a terrain mod's own id | `minecraft:overworld` |
| `[terrain.world] biomes` | Which biomes it has and where: `minecraft:overworld`, or a biome mod's own preset | `minecraft:overworld` |
| `[terrain.nether] terrain`, `biomes` | The same for the new world's Nether | `minecraft:nether` |
| `[terrain.end] terrain` | The shape of the new world's End (its biomes are the End's own) | `minecraft:end` |

An id the server doesn't know is ignored, and that level keeps its usual land.

**What it leaves out** (`[exclusions]`, in the new world, its Nether and its End only; the old world never changes):

| Setting | What it leaves out |
| --- | --- |
| `excludedMods` | Whole mods, by id, for example `["create", "mekanism"]`: their ores, trees, plants and rocks, their structures, their biomes and their mobs spawning by themselves. `minecraft` and `heroesevolved` can't be left out |
| `excludedBiomes` | Single biomes, for example `"minecraft:mushroom_fields"`; the biomes round them take their place |
| `excludedFeatures` | Single features, for example `"minecraft:ore_diamond"` |
| `excludedStructures` | Single structures, by set or structure, for example `"minecraft:pillager_outposts"` |
| `excludedMobs` | Single mobs that never spawn there by themselves, for example `"minecraft:phantom"`. Spawn eggs, commands and spawners players place still work |
| `alwaysKeep` | Things kept even though their mod is left out, for example one ore from a mod you otherwise leave out |
| `leaveOutLoot` | Also takes the left-out mods' items out of chests, barrels and other loot made in the new world, including what they add to vanilla's chests (on by default) |

What it can't do: recipes are the same everywhere, so players can still craft a left-out mod's things if they bring or
find the materials, and anything carried across still works.

`/heroesevolved newworld generation` shows what the file is doing: each level's terrain and number of biomes, the
seed, and for each mod left out how many features, structures, biomes, mobs and items it has. A mod id that isn't
installed or a single id that doesn't exist is flagged, so a typo shows.

## What fell before you: the Endborn and the relics

You weren't the first out of the hole. Time skipped inside it, and the **Endborn** (half enderman, half human) came out
years ago. They are the only ones here who know you, and they blame you for the End.

They hold the **relics**, one for each new power, in places the fallen light sealed: nothing there breaks, and there is one
way in. The first is a ship. Hold an ordinary **compass** anywhere in the new world and it points to her instead of home,
until her keeper is beaten. All of it is on [relics-and-dungeons.md](relics-and-dungeons.md).

## Admin controls

The console's **New world (2.0)** row and `/heroesevolved newworld` ([admin-menu.md](admin-menu.md)):

| Control | Command | What it does |
| --- | --- | --- |
| Cross selected now | `newworld cross [player]` | Sends them across now: power torn out (kept on record), ender chest left behind, the fall. A player held by the hole leaves it this way |
| Bring End pieces down round selected | `newworld debris [player]` | Three pieces of the End come down 40 to 80 blocks round them, with Aerolite |
| Visit the new world | `newworld visit [player]` | Puts them in the new world with nothing taken (they haven't crossed) |
| Allow / Bar old powers | `newworld oldpowers allow\|bar` | Whether those who crossed may be given the old twenty (for testing) |
| Undo selected's crossing | `newworld undo [player]` | Gives back the ender chest and the power they left (if nobody holds it now) and puts them at the old world's spawn |
| Cancel | `newworld land` | Every fall still in the sky strikes where it is |
| | `newworld status` | Who has crossed, how, the power they left, where they came down |
| | `newworld generation` | What `config/heroesevolved-new-world.toml` does: terrain, seed, and what its generation leaves out |

The black hole's row keeps **Release**: a held player goes back to where they came into the End from, with everything,
instead of crossing.
