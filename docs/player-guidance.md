# Finding your own way

Open the hero menu with **P** (or your rebound Powers key), or the eclipse button in your inventory, and choose
**Guide**. It is available before awakening and throughout the story. **J** opens the Journal for your current
story leads and discovered records.

The Guide explains things a player cannot easily infer from the world: assigning learned abilities, unbound
keys, the wheel, stamina, Mastery, fighting controls, your class's Ultimate (Fighting & rescue), carrying people,
breaking out of ice (and why your voice chat sounds muffled while frozen),
being frozen or slowed by someone else's stopped or slowed time (When you're stuck),
equipment, coats on your tools and conjured armour (Gear & machines), machine recipes and the powered
End portal. **Teams & allies** explains inviting a player, what allies get and Team PvP ([teams.md](teams.md)); the first time
you are near another player with no team, a field note points to it. Its instructions show your current key bindings. **Key bindings…** opens the binding list directly.
Scroll, use the arrow buttons, or use Up/Down and Page Up/Page Down to read; Left/Right changes topic.
Growing stronger also shows your own Evolved trial and progress after awakening.

**The Hungry Cage** explains the breach the Wither is dragged through, that anyone may enter (it scales to who does), solo play,
reading its body, fixed marks, jumpable rolling floor, three-hit stance breaks, baiting its charge into a pillar,
seven-second anchor feeds, the death blast (raise a shield or be thrown flat) and the exit torn open where it died. It
can be read before entering.

Following leads also describes the [warning from a future self](future-self-warning.md): a flickering breach can
return a day later with a visitor's warning. It needs no input or owned power and waits while its recipient is unavailable.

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

Out of the box this comes up for the Ability Wheel's R (gun reload and unload with Timeless & Classics Guns), Ability 4's X
and the Finisher's C (Minecraft's creative hotbar keys). **Settings → Key clash pop-up** turns it off; turning it back on
asks again about the pairs you kept. The Guide's "When you're stuck" topic explains it.

## Occasional field notes

A small card introduces useful controls and explains an unusual rule when you encounter it. Each note appears once
for your character in that world. A new note waits until you are calm and on your feet: not fighting, flying, in
water or on fire, in a menu, hiding the HUD, in the scripted dimensions, or recovering from a scene. Once it is up it
stays for thirty seconds, shown by a gold bar draining along its foot, and stays up while you jump, run, swim or fight.
Only a menu, the hidden HUD, a scene or the note that changed time holds you (top of the screen) puts it away, and
its time waits until it is back. Notes do not pause the game.
There are thirty quiet seconds between notes.
Low-stamina advice waits until you can safely read it.

Use **Tips: On/Off** in Guide to switch them off. The preference and the notes already shown survive death,
reconnecting and server restarts. The Guide remains available with tips off; enabling tips again does not repeat
ones you already saw.

## Words left behind

Ruined houses and Odessa's ordinary supply caches have an additional 40% chance to contain one of six civilian
journals. These are vanilla **Book and Quills**, with a named cover, the writer's name and three short entries. The
last sentence was never finished. They can be kept, shared, written in or signed like other books. Already opened
containers are not refilled.

| Journal | Writer | What their account can help you notice |
| --- | --- | --- |
| A Watch at Dusk | Miriam Vale | The people on a watch list, and glass that lights before a collector acts |
| Glass That Fed It | Elias Venn | The Wither's breach, shelter and feeding anchors |
| The Eye That Waited | Nessa Ward | A portal offering that waits while someone catches their breath |
| Under a Violet Sky | Owen Pike | Crystal feeds, grounding plates, updrafts and shelter in the End |
| The Bell Kept Ringing | Sela Moss | Fixed warnings, a gifted enemy's recovery, evacuation and the emergency band |
| Nine Quiet Footsteps | Arun Bellamy | A moving silence around a Company escort, and the cost of drawing attention |

These observations leave room to experiment. They do not reveal the finale's twist or require a particular power.
They are ordinary civilian accounts and do not grant story-note skill points. The existing signed story notes and
their rewards remain available alongside them.

## Operator tools

Operators can open the admin console with **O** (or their rebound admin key), or `/heroesevolved admin`.
Story includes **Wither: Containment Failure**: open a breach near the selected player, enter an eligible fighter,
advance the encounter's phase, finish it (the death scene, detonation and exit), read its live status or cancel and
return every fighter safely.
Debug includes **Replay tips** for the selected player and **Give civilian journal** for a random recovered notebook,
and **Hero team → Remove from team**; the Players page shows each player's team.
Story includes **Future-self warning** with omen, immediate warning, live status, cancellation and reset for the selected
player. Cancel all events also clears saved warnings for offline players.
The **Commands** tab searches the live server's registered mod commands, including village projects, traces,
blueprints and Mimicry tools. Select a template to open it in chat, replace its argument placeholders and submit it
when ready. These commands use the operator's location and explicit arguments; selecting a player in the sidebar
does not silently change a command's target. New commands appear automatically on refresh.

## Checking this feature

Run `gradlew.bat runGameTestServer --init-script tools/structure-gametest.init.gradle -PtestPackages=guidance` for
hint selection, personal preferences, persistence, invalid receipts and real loot generation. Run
`gradlew.bat runClient --init-script tools/guidance-preview.init.gradle` for the Guide at two GUI scales, every
field note, rebound/unbound keys and every journal page. Photos land in `build/guidance-preview/screenshots/`.
`gradlew.bat runClient --init-script tools/keyclash-preview.init.gradle` presses clashing keys, clicks each Key clash choice,
checks what it changed and photographs it into `build/keyclash-preview/screenshots/`.
Add `-Plive` for an actual login, HUD delivery and Tips-button check against an integrated server; its photographs
land in `build/guidance-live-preview/screenshots/`.

Journal text lives in `tools/survivor-journals.json`; run `python tools/generate-survivor-journals.py` after editing
it and `python tools/generate-survivor-journals.py --check` to check the generated loot. The generator adds a separate
optional roll to existing supplies and story loot. It does not change structures or refill containers.
