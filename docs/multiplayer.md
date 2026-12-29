# Playing on a server, hosting friends, Essential and modpacks

Heroes Evolved works on dedicated servers, in worlds you host for friends (Open to LAN, or Essential's Host World),
alongside the Essential mod, and in modpacks.

## What everyone needs

| Mod | Server | Every player |
| --- | --- | --- |
| Heroes Evolved (the same version) | required | required |
| TaCZ (Timeless and Classics Zero) | required | required |
| Simple Voice Chat | required | required |
| Simple Radio, with Lexiconfig | required | required |
| JEI, Jade | optional | optional |
| Essential | not needed | optional |
| FancyMenu | not needed | optional |

A player whose Heroes Evolved doesn't match the server's is turned away when they join, with a message that says so
and names both versions, for example: "Heroes Evolved on this server doesn't match yours (server 1.5 build 206, you
1.6 build 210). This version may not be the right one: check for a more up-to-date version of Heroes Evolved."
Update both to the same version. A player without Heroes Evolved is told the server runs it, and a player who has it
but joins a server without it is told that too. If another mod also doesn't match, NeoForge's list of mismatched mods
shows instead, with Heroes Evolved as one line in it.

## Settings

- **Gameplay settings belong to the server:** `config/heroesevolved-common.toml` in the server's folder (or the host's
  game folder for a hosted world) decides costs, durations, events and everything else that changes play. A player's
  own copy of that file has no effect on someone else's server.
- **The new world's ground (2.0):** `config/heroesevolved-new-world.toml` sets the new world's terrain and which mods
  its generation leaves out ([the-new-world.md](the-new-world.md), "For server owners"). It is the server's too.
- **Away from the keys:** a player who hasn't moved, looked round, clicked or typed for five minutes is left out of
  story and world events (Sylar, the Company, village calls, storms, meteors, travellers, visions, Isaac's paintings).
  Nothing new starts for them, though what is already under way carries on. Servers can change the time or switch
  it off (`events.afkMinutes`, 0 for off).
- **Comfort settings belong to each player:** camera shake, flashes, cold fog, severed limbs, the fighting-style mouse
  and dodge inputs, and the combo and Ultimate cameras (`config/heroesevolved-client.toml`, also in game under Mods →
  Heroes Evolved → Config, or the Powers screen).

## Flying, hovering and the server's flight setting

Servers normally kick anyone who floats in the air for a few seconds ("Flying is not enabled on this server"). Powers
that lift you (flight, hovers, launches, rides, being frozen mid-air in stopped time) are allowed by Heroes Evolved
itself, so you don't need to turn on `allow-flight` in `server.properties`. Floating with no power behind it is still
caught.

## Admins

The `/heroesevolved` commands and the admin menu need operator permission (level 2). Powers are one owner per world, on
a server as anywhere else: `/heroesevolved power remove <player>` frees a power for someone else, and giving a player a
different power frees the one they had for anyone.

## Players online, in Discord

A bot you make yourself can show your Discord server how many people are on, as its status and, if you like, as a
voice channel's name. It runs inside the Minecraft server; set it up in `config/heroesevolved-discord.toml`. See
[Players online, in Discord](discord.md).

## Hosting with Essential or Open to LAN

A hosted world is the host's own game acting as the server. Friends need the same mods as for a server (above); the
host's `heroesevolved-common.toml` is the server's. Nothing else changes: every power, event and story beat works for
guests the same as on a dedicated server.

## Essential

Essential's character preview and sidebar sit beside Heroes Evolved's title menu, and its pause menu works as usual.
Heroes Evolved changes nothing in Essential and needs nothing from it.

## Adding Heroes Evolved to a modpack

Heroes Evolved runs inside big modpacks such as All the Mods 10 + Aeronautics. Most packs don't ship every mod it
needs, so add the missing ones to the pack's `mods` folder along with Heroes Evolved, on the server and for every
player:

- **All the Mods 10 + Aeronautics** already has TaCZ, JEI and Jade. Add **Simple Voice Chat**, **Simple Radio** and
  **Lexiconfig** (for Minecraft 1.21.1, NeoForge).
- Use the NeoForge version the pack comes with; Heroes Evolved needs NeoForge 21.1.242 or newer.
- Packs with Sodium (or Embeddium) and with Sable's moving ships are fine: Heroes Evolved steps aside where those mods
  take over the same part of the game.

## Shader packs (Iris)

Heroes Evolved works with Iris and shader packs such as Complementary Unbound. Neither is needed; add them only if you
want them. With a pack on, powers' effects (set pieces, lightning, rings, glows) keep their own colours and stay smooth
and bright day and night, while the pack's lighting, shadows and bloom fall on everything around them. Bodies, poses,
dodges and copies move exactly as they do without shaders, and cast the pack's shadows. Breaches show the far side
through the opening, lit by the pack. With the pack off nothing looks different from a game without Iris.

One thing reads differently: during the Eclipse the sky is the pack's. The new moon still crosses the pack's sun and
covers it at totality, but its corona is fainter, the sky dims only part of the way, and the pack's own moon can rise at
dusk beside it. Hills, trees and buildings pass in front of it as they should. With a pack whose sun is round
(Complementary Unbound, or Complementary set to an Unbound sun style) the new moon is round too; with a square sun
(Complementary Reimagined) it stays square.

## Ragdoll mods (Ragdoll Reactions)

With Ragdoll Reactions (and Sable Player Ragdoll) installed, a fighting style's dodge, back flip, skid or lunge never
knocks you into a ragdoll: the move, its landing and its slide to a stop are yours. Everything else the mod reacts to
still throws you as usual: explosions you aren't dodging, heavy hits, hard landings and lightning. Being put somewhere by a
scene or a command isn't a crash either, so nobody is thrown off the spot a scene puts them on.

## Modpacks with their own main menu (FancyMenu)

Many modpacks use FancyMenu to replace the main menu with one of their own. Heroes Evolved's main menu (the eclipse, the
aurora round the Earth, its music and its buttons) always takes the main menu's place instead: FancyMenu's layout, and any custom menu set to
replace the title screen, are left off it. Every other screen FancyMenu customizes stays as the modpack made it; the ones it
leaves alone (the worlds, multiplayer, the options) open over a part of the same Earth.

## Buttons other mods add to the main menu

Quark, Create, Supplementaries and many other mods put a small button of their own on the main menu. On Heroes Evolved's they
stand together in the bottom right corner, above the copyright line, so none of them lies over the menu or the name. Click one as
usual; point at it to see which mod it belongs to. Quark's "Configure Quark Here!" bubble shows only in the pause menu.
