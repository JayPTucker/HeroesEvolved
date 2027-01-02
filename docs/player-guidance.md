# Finding your own way

There is no journal and no guide book in the world you fall into (the user, January 1, 2027: *"it does not exist in 2.0
world"*). What you need to know is said where it happens:

| Where | What it says |
| --- | --- |
| **The panel on the right of the screen** | What to do next, and which way it is |
| **Tips** | A control or an unusual rule, the first time it matters to you |
| **A move's card** (hero menu, Loadout and Build) | Whether to tap, hold, release or press again, what it costs, its rank, and what opens it |
| **The Mastery bar** at the foot of the hero menu | Point at it: where Mastery comes from, and the feat Level 20 takes as well, with how far you have got |
| **People** | The way, the news, and what things are ([Peter](the-new-world.md) knows nearly everything that turns up) |
| **Item tooltips and [JEI's information pages](jei-and-jade.md)** | What a thing is for and where it is found |

The **hero menu** (**P**, or your rebound Powers key) has only **Team** and **Settings** until your gift wakes. Then it has
**Loadout** and **Build** too, and the eclipse button in your inventory opens it as well.

**Someone with a power asleep in them is told nothing:** finding out is the point. Whoever has no power at all there is told by the
panel, opened out, what they are waiting for and when that world's sun next goes dark ([the-new-world.md](the-new-world.md#a-new-power)).
A Formula used there says it does nothing, and keeps its dose.

(What the book and the Journal said, word for word: [activating-evolution.md](volume-one/script/activating-evolution.md).)

## The panel on the right

It keeps to a few words: what the story asks next, with the distance and an arrow, or else the next objective.

- **Hold the player-list key** (Tab, unless you rebind it) and it opens out: the whole of what is known, and the objective you
  are on.
- It opens out by itself for a few seconds when what to do next changes.
- **Settings → What to do next** hides it. It hides itself while a menu is open, in a great fight, and with F1 or F3.

If you joined after the others, chat tells you what you missed, once, as you reach the town.

## Objectives

Things worth doing, each with a reward. **The reward is yours the moment you have done it:** a toast says what was paid, the
items go into your pack (or at your feet if it is full), then the experience. If you were down, or watching a scene, it waits until
you are up.

| Part | Objectives |
| --- | --- |
| Your Gift | Something Inside (your gift wakes), A Way to Fight (choose a class), Practice (spend a skill point), Power Levels 5, 10, 15 and 20, Unleashed (cast your Super) |
| Other People | Not Alone (join a team), Better Together (fire True Blue, for an Aurora or a Sunborn) |
| Volume Two, Chapter One: "Reborn" | Only for whoever crossed into [the new world](the-new-world.md#what-to-do-next), and each comes up when the story gets near it |
| Volume Two, Chapter Two: "Truth and Consequences" | The same, once the smoke stands over the land; it comes before Chapter One's |

- The panel follows the next open one. An operator can have somebody's follow another (`/heroesevolved objectives track <player> <id>`, and `auto` to go back).
- **Better Together** is only for someone whose power is part of a combo (Aurora and Sunborn).
- In an older world, before you have crossed, there is one more: Answering the Call (help a village through an emergency).
  Volume One's great fights (the way back, Claire, the Living Seal and what comes after it) are there only where
  [Volume One](volume-one/README.md) is awake.
- Done stays done: losing your power (the Shanti strain) never takes an objective back, and dying keeps them.

### FTB Quests

With FTB Quests installed, the server writes a **Heroes Evolved** chapter into
`config/ftbquests/quests/chapters/heroes_evolved.snbt` when it starts (only if the file isn't there, so a pack's edited
copy is kept). It has a quest for each objective, in the same rows, ticked when the objective is done. It gives no reward of its own:
the objective has already paid it. Volume Two's quests can't be seen until they are done, because the quest book is the same for everyone.
A chapter we wrote before January 2027, with rewards to claim, is set aside as `heroes_evolved.snbt.old` and written again. Turn this off with
`compat.ftbQuestsChapter = false` in the mod's config; delete the file to have it written fresh.

## Key clashes

The first time you press a Heroes Evolved key that Minecraft or another mod also uses, a **Key clash** box opens
instead of doing both at once (nothing fires on that press). It names the other actions and offers:

| Choice | What it does |
| --- | --- |
| Keep *key* for this, unbind the others | The other actions become unbound; give them new keys in Key bindings later |
| Choose a new key for this | Press the new key (Shift, Ctrl or Alt with it makes a combination; middle and side mouse buttons work). If the new key is also shared, the box asks about that one |
| Keep both (don't ask again) | Both stay on the key; asked again only if either moves to another key |
| All key bindings… | Opens Minecraft's controls list |
| Decide later | Closes the box; the next press asks again |

Out of the box this comes up for Ability 4's X
and the Combo key's C (Minecraft's creative hotbar keys). **Settings → Key clash pop-up** turns it off; turning it back on
asks again about the pairs you kept.

## Tips

A small card at the top right introduces a control, or explains an unusual rule, when you first meet it. Each comes up once
for your character in that world. A new one waits until you are calm and on your feet: not fighting, flying, in
water or on fire, in a menu, hiding the HUD, in the scripted dimensions, or recovering from a scene. Once it is up it
stays for thirty seconds, shown by a gold bar draining along its foot, and stays up while you jump, run, swim or fight.
Only a menu, the hidden HUD, a scene or the note that changed time holds you (top of the screen) puts it away, and
its time waits until it is back. Tips do not pause the game, and there are thirty quiet seconds between them.

**Settings → Tips: On/Off** switches them off. That, and the tips already shown, are saved for your character in this world: they survive death,
reconnecting and server restarts. Turning them on again does not repeat ones you already saw.

| When | What it tells you |
| --- | --- |
| On your feet after the fall | The panel on the right, and where you wake if you die |
| Your first visit to a town | How to ask the way, trade and stay out of trouble |
| One of the tall ones in sight | Water |
| The first quiet moment | The key for your team and your settings |
| Somebody at arm's length | That people can be carried, and how ([carrying.md](carrying.md)) |
| Your gift wakes | Your hero menu, and putting moves on keys; then choosing a class, your Super, spending points, your fighting style, and the **Movement** key (Left Alt unless you rebind it) with a direction to dodge, Barrel Roll or backflip |
| Your stamina has run low (told once it is safe to read) | How it comes back, and what a power held past an empty bar does to you |
| Power Level 3 | That monsters keep pace with the Power Levels near them, and by how much |
| Power Level 19 | That Evolved takes a feat, and where to see yours |
| Another player near, and no team | Teams ([teams.md](teams.md)) |
| A coat for your tools opens | Putting it on a key, and what it costs |
| A friend near with another of 2.0's powers | Your powers can meet, and how to try it ([new-power-reactions.md](new-power-reactions.md)). Chat names each one the first time it happens |
| A whole charged set of Eclipse armour on | The key its Totality is on |
| A relic whose power you don't have, in hand or on | The relic key |
| The light of [a ring of fire](eclipse.md#a-ring-of-fire) | What it does for you, to leave a Block of Helixite out under it, and to keep the glasses on |
| A village's call on your radio | The flare's colours, and how to quiet it |

The new powers have tips of their own, each when its moment first comes: a Worldwalker's first open seam, and the hilt once it answers; a Redshift's
first late images; a Shade's second shadow; what a Heavyweight's load does, and every place full; an Overgrowth's first plant in
blossom; the first thing an Entropy made old; a Duplicate's shared hearts; a Mirage's first lie believed all the way.

## Words left behind

About one chest in eight in a town's houses holds a **civilian journal**: a vanilla **Book and
Quill** with a named cover, the writer's name and three short entries. The last sentence was never finished. They can be kept,
shared, written in or signed like other books. Containers somebody has opened are not refilled.

| Journal | Writer | What their account can help you notice |
| --- | --- | --- |
| A Watch at Dusk | Miriam Vale | The people on a watch list, and glass that lights before a collector acts |
| The Cooper Who Mended | Daria Holt | A gifted enemy that heals, the moment it falters, and the red line that ends it |

They leave room to experiment, don't need a particular power, and grant no skill points. Volume One's other journals, its
ruins and Claire's diary are written down in [its own pages](volume-one/the-bunker.md).

## Operator tools

Operators can open the [admin menu](admin-menu.md) with **O** (or their rebound admin key), or `/heroesevolved admin`.
Its list also holds offline players (search by name or UUID); edits to them wait and apply when they next
join, with a list of what is waiting and a way to cancel it. `/heroesevolved player <name> <action>` and
`/heroesevolved offline list|cancel|find` do the same from chat ([admin-menu.md](admin-menu.md), "Offline players").
The Player page has **Replay tips**, **Give civilian journal** (a random recovered notebook) and **Remove from team** under
**Objectives**. The **Story** page has every part of the story and every cutscene in order.
The **Commands** page searches the live server's registered mod commands, including village projects, traces,
blueprints and Mimicry tools. Select a template to open it in chat, replace its argument placeholders and submit it
when ready. These commands use the operator's location and explicit arguments; selecting a player in the sidebar
does not silently change a command's target. New commands appear automatically on refresh.

## Checking this feature

`py -3 tools/test.py guidance` checks which tip comes when, personal preferences, persistence, invalid receipts and real loot
generation. `py -3 tools/preview.py guidance` photographs every tip, the Settings page at two GUI scales, the way to the key bindings,
rebound and unbound keys, and every page of the civilian journals, into `build/guidance-preview/screenshots/`. Add `-Plive` for an actual login, a tip on the
HUD, the Tips switch against an integrated server, and the eclipse button and Powers key before and after awakening
(`build/guidance-live-preview/screenshots/`). `py -3 tools/preview.py objectives` shows a reward paid, the panel shut and opened out, and the admin page.
`py -3 tools/preview.py keyclash` presses clashing keys, clicks each Key clash choice,
checks what it changed and photographs it into `build/keyclash-preview/screenshots/`.

Civilian journals' text lives in `tools/survivor-journals.json`; run `python tools/generate-survivor-journals.py` after editing
it and `python tools/generate-survivor-journals.py --check` to check the generated loot. `tools/generate-town-buildings.py`
puts the roll into the houses' chests.
