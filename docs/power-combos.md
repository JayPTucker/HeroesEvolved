# True Blue: the one combo

Aurora and Sunborn have one combo, and it is the only thing their two powers do together. It needs no foe, and it breaks
blocks. **It takes both of you, every time:** one player alone can never set it off, and nothing either of you does by
accident will. (The old world's twenty-four combos went with it: [what they were](volume-one/combos.md).)

1. **Stand together.** Both of you need Power Level 10 (or to have beaten the Navigator together in the story of the
   [first town](the-new-world.md#the-ship-the-needle-points-at), where you learn it early, or to be at one of that story's two walls of force), your feet on the ground, and to be within 3.5 blocks of each
   other in plain sight, and not foes: teammates (even while your team spars), or anyone at all where PvP is off. Where PvP is on, join a
   team first (`/heroteam`, [teams.md](teams.md)); at those walls and in the Navigator's hold any two of you will do.
2. **One of you presses C** with no glowing foe under the crosshair. You hold out a hand, with your own light in the palm,
   for **8 seconds**. Press C again to take it back.
3. **The other presses C** and takes it. You step in side by side with your inside hands together. Green runs down one arm
   and gold down the other, they wind round each other where the hands meet, and they turn blue. A thin line shows where
   it will go, and a ring shows how wide.
4. **Two and a half seconds later it fires:** a blazing blue beam three blocks wide and up to 48 long, for a little over
   three seconds. **The Aurora aims.** Before it fires the two of you turn with their look; after, the beam swings
   slowly after it, up to 50 degrees to either side.
5. **Press C to let go,** either of you, at any time. Before it fires nothing comes of it. While it burns, it ends there.

| | |
| --- | --- |
| **Damage** | About 8 every fifth of a second at Power Level 10 and 13 at Level 30: 120 to 200 for a foe that stands in all of it. It drives foes back along it; a boss stands its ground. Friends in it aren't hurt |
| **What it breaks** | Whatever is in its way, the harder the slower. Ores drop what is in them; everything else is burnt to nothing |
| **What only it breaks** | A [force field](force-field.md). It burns through one skin after another; another player's wall, or a story's, stops the beam until the last of them goes. Your own you shoot straight through |
| **What stops it** | Bedrock and anything else unbreakable, chests and every other block that holds something, protected and claimed ground, story places, and anything built by a player who isn't one of you or your friend |
| **Cost** | 40 stamina each |
| **Cooldown** | 3 minutes for both of you, on the **Combo** ring at the top left. Let go before it fires and it is 10 seconds; spent on one of the story's walls, 15 seconds |

While your hands are together you can't walk or use anything else, and what hits you does half damage. Being frozen,
switched off, thrown or killed pulls your hands apart and ends it. **Shift + C** (combos off) means nobody can ask you.

**Shift + C** switches it off and on for you (saved with your character).

## Settings

The client config has **Combo camera** (the pulled-back view while it fires).

## For server admins

`/heroesevolved combo list | start <player> [partner] [combo] | stop [player] | reset [player] | toggle [player]`, and
a **Power combos** row on the admin menu's Powers page (play it for the selected player with the nearest partner, clear
their cooldown, switch it off or on for them, or stop it). Its numbers are `combo_true_blue` in `power_balance.json`
([stamina-balance.md](stamina-balance.md)). It starts with no foe, where the Aurora looks. `combos.trueBlueBreaksBlocks` in the
common config (on by default) decides whether it breaks blocks; switched off, it burns foes and stops at the first wall.
