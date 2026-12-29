# Servers, hosted worlds and other mods: notes for agents

How the mod stays playable on a dedicated server, in a world hosted for friends (LAN, Essential's Host World), and next
to big client mods such as Essential and FancyMenu, and the checks that prove it. Written from the November 2026 compatibility pass.

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Three ways the game runs

| Setup | Who runs the server | What can break that single-player hides |
| --- | --- | --- |
| Single-player | the player's own game (an integrated server in the same JVM) | nothing: packets are handed over as objects, both halves share static state |
| Hosted world (Open to LAN, Essential's Host World, e4mc) | the host's game; friends join over the network | everything below for the guests, and server code reading the host's client state |
| Dedicated server | a server install with no client classes at all | everything below, plus any server path that loads a client class crashes the server |

The mod is required on both sides (the payload registrar's version string, `VersionMismatch.NETWORK`, must match),
as are TaCZ, Simple Voice Chat and Simple Radio. Essential, JEI and Jade are optional.

**Single-player opens world after world in one process.** A static field outlives the world it was about, and the next
one's `getTickCount()` starts again from 0 (its game time is its own too), so a "last time" kept in one can be hours
ahead of the clock it is compared with. Killed just before the player quit to the title, Peter and Claire stayed away in
the next world for as long as the last one had run, and one press of the console's Eat counted as the first of two in
another world. Clear every static on `ServerStoppingEvent` or `ServerStartedEvent` (`PeterHome.stop`, `BlackHole.started`);
a test posts that event to the handler and looks at what is left (`CompanionGameTests.aWorldClosedWhileTheyAreDead...`).

## Dedicated servers: never load a client class

- **A development server still has the client classes; a real one doesn't.** NeoForge 21.1's dev runs (including the
  game-test server) use the joined jar and do not hide `net.minecraft.client`, so code that touches `Minecraft`, a
  renderer or a screen on a server path passes every test and then crashes a real server with
  `NoClassDefFoundError`. **`tools/client-class-tracer.gradle` closes that gap:** it attaches `tools/ClientClassTracer.java`
  as a Java agent, logs the first load of every client class with the stack that loaded it, and fails the task if a
  Minecraft client class, or a NeoForge client class reached from our code, was loaded. `rewind-gametest.init.gradle`
  applies it, so every full suite (and GitHub) checks this; so does the multiplayer check's server. The log is
  `client-class-loads.txt` in the run's game directory.
- **Allowed on servers:** NeoForge loads `net.minecraft.client.server.LanServerPinger` itself (its dedicated server
  advertises to the LAN and ships that class), plus a few of its own `net.neoforged.neoforge.client` classes. The
  tracer's `shippedOnServers` list names the first; add to it only for loads with no `com.jayptucker` frame.
- **Where client code lives:** `client/`, `gui/`, `render/`, `input/`, `particles/`, `entity/client/`, the mixin
  config's `client` list, `@EventBusSubscriber(value = Dist.CLIENT)` classes, and the body of a `playToClient` handler
  that calls a static method on one of those (`BurnPayload.handle` → `client.BurnClient.set`). The first full-suite run
  with the tracer (1,343 tests) loaded no client class, and a static sweep found no subscriber touching client code
  without `Dist.CLIENT`.
- **The verifier trap.** A common class is checked when it links, method by method. `Player p = Minecraft.getInstance().player`
  in a common class makes the verifier load `LocalPlayer` to prove it is a `Player`, so the class fails to link on a
  server even if that line never runs. Keep every client type inside client classes; common code calls them through a
  static method with plain arguments.
- **Configs.** `ClientVisualSettings` is a CLIENT config: never read it on a server path (it is never loaded there).
  `HeroesEvolvedConfig` is COMMON and is not synced, so the client must never read gameplay numbers from it; client
  code reads only constants (`FlightService.TEMPEST_*`) and synced state. The one client read today,
  `flightTrailIntervalTicks` in `FlightVaporClient`, is cosmetic. Tables both sides need (`power_balance.json`,
  `skill_trees.json`, blueprints, the End rituals) are read from the jar with `getResourceAsStream`, not from a data
  pack, so a remote client has them too.
  Numbers players read in text (a field's radius, a held drain under `staminaCostScale`) are worked out on the
  server and sent as text by `ability/ConfiguredText` (`ConfiguredTextPayload`), which the card header's drain
  (`PowerBalance.describe`) reads too ([guidance-and-admin.md](guidance-and-admin.md)).
- **A dedicated server has no colour maps.** `GrassColor` and `FoliageColor` read a table that only the client fills
  (from `colormap/*.png`, with its resources). On a server they start as zeros, so `Biome.getGrassColor` and
  `getFoliageColor` return 0 there (black), while colours a biome sets outright (sky, fog, water) are right. The game
  tests' server and single-player share the client's table or never draw, so only a real server shows it: a breach's
  far side drew its grass and leaves black for players on a hosted server (reported as a shader bug, because it was
  first seen under Complementary). Send the biome (its registry id: biomes are synced with the server's ids) and colour
  on the client with its own resolvers (`BreachSnapshot.biome`, `BreachViewClient.Getter.getBlockTint`).

## The floating kick: powers that hold a player up

- **Vanilla kicks a player who floats about four seconds** on a server with `allow-flight=false` (the default): "Flying
  is not enabled on this server". Only creative flight, Levitation, an elytra, a riptide, riding, or zero gravity
  exempt them. Single-player never checks, so this was invisible until the multiplayer check: the server kicked its
  player while Induced Radioactivity's moves held them aloft.
- **`ability/Airborne.excused(player)` is the one question,** asked by `mixin/ServerFloatingMixin` on the two floating
  reads in `ServerGamePacketListenerImpl.tick` (a false answer takes vanilla's own grounded branch, which resets the
  count). A player is excused while the server is moving them (`hurtMarked`), a stamina drain is running, time around
  them is stopped or slowed, they are falling into the new world (`Landfall.falling`: a client loading a new dimension
  sends no movement, and its last word stays "floating"), and for `GRACE_TICKS` (five seconds) after any of those or after a move
  (`AbilityUseService.activate`/`release`, `ComboStyle.pay` and `PlayerEnergyService.pause` stamp it). A new way to
  hold a player in the air adds a branch to `held`, or calls `Airborne.moved` while it holds them.
- **Powers that are flight** (Flight, Flame Flight, Telekinesis, a winged morph) grant `NeoForgeMod.CREATIVE_FLIGHT` or
  `mayfly` instead, which vanilla already accepts. Keep doing that for anything the player steers through the air.
- Admins never need to turn on `allow-flight` for the mod; a client flying on its own, with no power behind it, is
  still kicked. `AirborneGameTests` checks both.

## The server is stopping

- **Whatever moves a player to another world, or lands a player's killing blow, as the server stops runs at
  `EventPriority.HIGHEST`.** Other mods let go of their data on `ServerStoppingEvent` too: FTB Quests drops its quest file
  there (through Architectury, at `HIGH`), then throws on the next `PlayerChangedDimensionEvent` or kill by a player. At
  normal priority `TimeIntroEvents.stopping` sent a player home from the time vision after that, and the server crashed as
  it stopped (December 23, 2026). The same fault was in `Cutscenes`, `WitherEvents`, `VibeEvents`, `TimeRewindEvents`,
  `TelepathyEvents` and `CryoEvents`.
- **Don't leave it to the logout.** The server logs everyone out after that event and before it saves the worlds, so a
  handler of `PlayerLoggedOutEvent` that throws there loses everything since the last autosave. Blows stored in stopped
  time landed in it; `TimeRewindEvents.onServerStopping` lands them now. If a logout of yours can kill or teleport, do it
  for everyone online in the stop handler first.
- **Quitting a single-player world is the other way round:** the owner logs out first, on an ordinary tick, and that stops
  the server. `/stop`, a host's panel and a killed game stop it with players still in.
- **Test it with a bus of its own** (`ServerStoppingGameTests.stop`): one class of ours, a listener at `HIGH` that looks at
  the player, and nothing else on the test server closed. To see the real thing, run a test that leaves a real
  `ServerPlayer` in place as it succeeds, with `-- -PftbQuests=<a mods folder>` (FTB skips fake players): the test server
  stops like any other.

- **"Saving worlds" could last for ever** (December 2026, a preview closed while Odessa was still being made). Vanilla's `stopServer` lets
  `ChunkMap.processUnloads` run its queue until it is empty. A chunk whose neighbour is still being generated goes to the back of that same queue,
  and the neighbour's last step waits for the very thread that is going round. `mixin/StoppingServerMixin` gives each level 20 ms at a time there, so
  the waiting steps are done in between. Seen with an agent attached to the hung game: `updatingChunkMap` full, `ticketTickCounter` standing still.

## Packets are only encoded off single-player

- **Single-player and game tests never encode a packet.** The integrated server's connection is in memory and passes
  payload objects straight across, and test players use fake connections. A codec that drops a field, a list over its
  `ByteBufCodecs.list(n)` cap, a registry-bound codec read before registries sync, or a payload over the size limits
  (about 1 MiB to a client, 32 KiB to the server) only fails over a real network: on a server, or for a guest in a
  hosted world. The client is then disconnected with a decoder error. A list past its cap fails on the sending side:
  the server can't encode it and drops the player (Claire's nine replies against the dialogue box's eight, December
  2026). Give a capped list one shared constant, cut to it in the payload's compact constructor, and keep what feeds
  it inside the cap on purpose (`DialoguePayload.MAX_REPLIES`, paged by `Dialogue.Script.ask`).
- **Words written by the game or by people go through `network/Fits`.** `writeUtf(s, 256)` doesn't cut a longer line, it throws,
  and whoever was to get the packet is dropped from the server. The console's status line for Sylar grew to 293 characters
  during his fight, so opening the admin menu threw the admin out (December 28, 2026). `Fits.write`, `Fits.text`, `Fits.lines`
  and `Fits.list` cut to what the packet carries; ids and enum names can stay as they are.
  `AdminStoryGameTests.theLongestStateStillFitsItsPacket` encodes the longest state there can be. Copy it for a payload that carries a
  status line.
- **The multiplayer check is the test for that** (below). Run it after adding or changing payloads, and bump the
  registrar's version string (`VersionMismatch.NETWORK`) when the set of payloads changes.
- **A serverbound handler must check its sender.** Anyone on a server can send any payload with any values.
  `AdminService.handle` refuses non-admins; follow that pattern for anything that changes another player or the world.
- **A boss's carry rides a seat; placing a player each tick is not smooth.** The End Dragon's Talon Snatch teleported
  the caught player under its talons every tick. Previews and game tests looked right; the multiplayer check measured
  the carried player's own client drawing them up to 12 blocks from the Dragon it showed (clients draw other entities
  a few ticks behind the server) and its camera stalling for frames, then jumping 6 blocks. It now rides Flight's carry
  seat with a `TALONS` hold, so each client places them under the Dragon it draws (the bosses skill's
  built-bosses.md has the details). Judge smoothness by each frame's camera step, not by where things are each tick:
  the seat alone measured 0.0 blocks off every tick and still jumped 3 blocks at the start of most ticks.
- **A fast entity moved by setting its position needs sending every tick.** Vanilla sends most entities' positions
  every third tick (`EntityType.Builder.updateInterval`, 3 by default, the Dragon included) and clients ease toward
  each over three ticks; when one packet arrives a client tick late, the entity stands still for a tick, then leaps.
  Set `hasImpulse = true` on each tick it moves (`SealFight.place`) and the tracker sends it that tick.
- **A push that lasts goes through `network/ImpulsePayload`** (December 2026). A velocity packet (`hurtMarked`)
  replaces what the player was doing, so one a tick cancels their steps and their jumps and still moves them less
  than asked. `ImpulsePayload.push(player, vector)` has the player's own client add a small vector to its motion
  (capped at `MOST`, ignored for spectators and passengers), so a current, a wind or a tide can be walked against.
  The Wither's Undertow is the first user; the story is in the bosses skill's built-bosses.md. The End Dragon's
  Wing Gale is the second: it piled velocity onto the server's stale copy and blew a real client 18 blocks.

## When a player's copy doesn't match the server's

- **What NeoForge 21.1 does.** On joining, the client lists its channels and the server's
  `NetworkRegistry.initializeNeoForgeConnection` negotiates them (`NetworkComponentNegotiator`). On a failure the server
  sends `ModdedNetworkSetupFailedPayload` (a map of channel id to reason) and disconnects with
  `multiplayer.disconnect.incompatible` ("Incompatible client! Please use NeoForge ..."); the client's
  `ClientConfigurationPacketListenerImpl.createDisconnectScreen` then opens `ModMismatchDisconnectedScreen`, a
  "Connection Lost" table with one row per failed channel. For us that was up to two hundred rows of "payload version
  179 / 180" with no word about updating.
- **The negotiator stops at the first kind of failure:** channels the client has and the server lacks, then channels
  the server has and the client lacks, and only then version or flow mismatches. A build that added a payload therefore
  fails as "missing on the server" for just the new channels, with no version in the reason. Don't rely on the
  version.mismatch reason being there.
- **Both sides answer it, through `network/VersionMismatch`:**
  - **server:** `mixin/NegotiationFailureMixin` (`@WrapOperation` on the `new ModdedNetworkSetupFailedPayload` in
    `initializeNeoForgeConnection`, `require = 0`) folds every `heroesevolved:` row into one, `heroesevolved:version`,
    naming the server's build and the client's (read from the client's own channel list), or saying the client lacks
    the mod. It is `translatableWithFallback` with English fallback, so a client with an older copy, or none, reads it.
  - **client:** `mixin/MismatchScreenMixin` (`@ModifyReturnValue` on `createDisconnectScreen`, `require = 0`) hands
    NeoForge's screen to `client/MismatchScreens`, which reads its rows (`ModMismatchScreenAccess`) and, if only ours
    failed, shows a vanilla `DisconnectedScreen` titled "Heroes Evolved doesn't match this server" with the message;
    if other mods failed too, it leaves NeoForge's table and folds our rows into one. From an older server it names the
    server's build when NeoForge's reason gives it, and says "doesn't run Heroes Evolved" when the core channels
    (power sync, stamina) are all missing there. Other mods' rows are never changed.
- **What a version is.** `mod_version` in `gradle.properties` is 2.0 (from December 23, 2026), so the version shown is
  `2.0 build 235`, with the registrar build. Bump `mod_version` with each release so players can tell copies apart.
- **Not covered:** a vanilla (non-NeoForge) client (NeoForge's own message), and the server list: NeoForge 21.1's ping
  carries no mod list, so the mods.toml `displayTest` doesn't mark an entry, and nothing can warn before joining.
- **The check:** game tests `network/VersionMismatchGameTests` run NeoForge's real negotiator on channel lists like a
  join's. For real builds, copy the source twice to a scratch folder (an archive of `origin/main` for a build from
  before a change), change `mod_version` and `NETWORK` in one, run its server (`-PcheckPort=N`), and run the client
  with `-PcheckMismatch=true`: it expects to be refused, photographs `mismatch-refused.png` and fails unless the screen
  names Heroes Evolved and says what to do.

## Hosted worlds (LAN, Essential)

- A hosted world is an integrated server that guests reach over the network, so guests see everything a dedicated
  server's players see. The host's client and the server share one JVM, which hides two mistakes that only hurt
  guests: **server logic reading client state** (a `Client*` class, `Minecraft.getInstance()`) applies the host's view
  to everyone, and **client code reading the integrated server** (`getSingleplayerServer()`, `ServerLifecycleHooks`)
  shows guests nothing. Neither exists today (a sweep found client state read only by `Dist.CLIENT` handlers and
  payload handlers, and `ServerLifecycleHooks` only in a prologue debug helper). Keep it that way.
- Essential's Host World publishes the integrated server like Open to LAN; nothing in the mod asks whether a server is
  single-player, published or dedicated, which is right: decide by players, not by server type.
- **Essential opens a world as `publishServer(null, false, port)`:** no game mode forced on anyone (so survival
  players stay in survival) and commands off for guests (`McIntegratedServerManager`). Its guests reach the host
  through ICE, which under the hood is a `LocalChannel` that `Mixin_IceChannelIsNotLocal` marks as not in memory, so
  packets are encoded as on any network.
- **The hosted-world check** (`uitest/HostedWorldCheck`, `tools/hosted-world-check.init.gradle`) is two real clients:
  the host makes a flat survival world and publishes it the way Essential does, without online sign-in
  (`setUsesAuthentication(false)`), the guest joins it over the network, and the host's driver plays the scenes for
  both. Each flies round the other (started by the server), then each makes a gesture at the other, then each flies
  **by its keys** as a player does (jump twice, a scroll notch, forward held: `pilot` presses them), then both reload
  their resources and the host flies once more. Each client checks that it draws the other player in the flight pose
  (`ClientFlightVisualState`, `FlightPoseRenderer.frame`) and the gesture (`ClientArmPoseState`), and photographs both
  sides. While one flies, both clients sample every tick how often it is posed and how even its steps are. It is the
  only check where one player watches another's powers over a real connection. Run the host, then the guest, as two
  background runs (the one exception, with the multiplayer check, to one Gradle job at a time): `-Prole=host`, then
  `-Prole=guest`, optionally `-Plag=120` on the guest.
- **What it found (Trello, December 2026: "flight and other animations broke on an Essential server", the user
  hosting):** flights started by the server looked right, but a flight taken off **by the keys** was drawn upright on
  the other client, 0 of 45 ticks posed, both ways. The takeoff's jump was the last velocity the watcher was sent, and
  the drawing trusted it ([powers/flight.md](powers/flight.md), "Another player's `getDeltaMovement()` is stale").
  Nothing in it was Essential's: Essential's own posing (`resetPose` at the head of `HumanoidModel.setupAnim`, its
  pose transform before the hat copies the head) changes nothing without an emote or cosmetic playing. Still not
  covered: signed-in Essential (emotes, cosmetics, its relay), which a dev account can't reach.
- **With `-Plag=120` it found a second bug:** the guest's double tap never took off. The guest had landed from its
  jump before the server's answer arrived, and landing ends a flight once airborne. The client now holds the player
  up while it waits ([powers/flight.md](powers/flight.md), "Predict a takeoff the client asked for"). Run the check
  with lag as well as without whenever a change touches what a key starts.
- **Lessons from building it:**
  - **A delayed connection must keep its order.** The lag handler first gave every message its own Netty timer;
    messages overtook each other, the compressed stream broke ("incorrect header check") and the guest was dropped.
    Hold messages in one queue per direction, each due no earlier than the one before, with one timer per queue (the
    `heroes_check_lag` handler in `HostedWorldCheck`, added first in the pipeline).
  - **Tell a client what to do before you move it.** A "look ahead" line sent after the teleport reached a lagged guest
    after its new position, so it flew its first second staring at the ground. Commands for a scene go out first.
  - **Judge smoothness only from the flyer's own client.** Watched from another client, a flyer's steps stall and jump
    with network jitter whatever the mod does; the watcher's check is that it is drawn posed.
  - **Stand the scene clear of the origin:** the stasis bunker is built there, so a watcher at (0, 0) stood inside it.
  - **Drive what a player drives.** The first version started flights from the server, mid-air, and passed while every
    real flight was drawn wrong for everyone else: real play starts with a jump. Press the keys (`KeyMapping.setDown`,
    a posted `InputEvent.MouseScrollingEvent`) for the path players take.
  - **A client keeps the last way it was told to look.** A watcher still turned toward the guest on the ground steered
    its next flight into the grass; level the look before a new flight.

## Essential

Essential (essential.gg) is a client mod many players run: cosmetics and emotes on the player, a rebuilt title and
pause menu, screenshots, friends and world hosting. It has a NeoForge 1.21.1 build, and its source is public
(`SparkUniverse/Essential-Mod` on GitHub; its mixins are in `src/main/java/gg/essential/mixins`). `gh` isn't installed
on the Windows machine, so use GitHub's web API with `curl`. **Its licence only allows reading it,** so use it to fix
compatibility problems: never copy or port it, and don't open its emote code to write our animation.

- **Its menus.** On the title and pause screens Essential adds proxy buttons and lays its sidebar out around the vanilla
  buttons it finds by label (`menu.singleplayer`, `menu.multiplayer`), reading their positions live
  (`VanillaButtonConstraint`). `TitleMenu.arrange` moves those same buttons by translation key, and Essential's layout
  follows them. `TitleGuests` moves and restyles other mods' buttons but leaves Essential's own proxy buttons as and where
  they are ([title-screen.md](title-screen.md), "Other mods' buttons").
- **Its player rendering.** Essential mixes into `PlayerRenderer`, the armor and held-item layers and the skin, as we
  do (`BurnSkinMixin`, `SeveredArmorMixin`, `SeveredHandItemMixin`, `PlayerModelMixin`). Ours are `@Inject`s at HEAD,
  TAIL or RETURN, which every other mod's injections leave in place.
- **Checking it:** `tools/client-mods-check.init.gradle` with `-PclientMods=<path to the Essential jar>
  -PcheckMods=essential` photographs the title screen (with and without whatever notice Essential opens), a power in
  use from the front and in first person, the pause menu and the Powers screen. The jar Modrinth serves
  (`Essential_<version>_neoforge_1-21-1.jar`) is Essential's loader with the mod inside; it goes in the mods folder as
  is. Nothing downloads it for you.
- **What the November 2026 run showed** (Essential 1.5.2, offline dev account): it loads with our mixins and logs no
  warning against `heroesevolved.mixins.json`; our title, eclipse sky and restyled buttons stay centred with Essential's
  character preview on the left and its sidebar on the right; its pause menu, our HUD, Pyrokinesis's fire and the
  Powers screen all draw. An offline account makes Essential open an "Account authentication failed" notice over the
  title screen (Escape closes it). Not covered without a signed-in account: cosmetics, emotes and Host World itself
  (its server side is the hosted-world case above).

## FancyMenu

FancyMenu (Keksuccino) lets modpacks lay out their own title screen; All the Mods 10 and many others ship one. Over ours
it hid the eclipse and left our icon buttons poking through its layout, so **our title screen wins** (Trello, December
2026). Its licence (DSMSL) allows reading, not copying; FancyMenu is optional and not on our classpath.

- **One guarded class, `compat/fancymenu/FancyMenuLink`,** reaches it by name, every call in try/catch with a `broken`
  flag that logs once:
  - **the blacklist hook FancyMenu offers other mods:** `ScreenCustomization.addScreenBlacklistRule` takes a
    `ScreenBlacklistRule` (made with `java.lang.reflect.Proxy`, since the interface isn't on our classpath) that
    returns true for `TitleScreen`; FancyMenu then puts no layout, background or editor on it;
  - **a custom GUI set to replace the title screen** (`overridden_screens` in its config) arrives as a
    `CustomGuiBaseScreen` in `ScreenEvent.Opening`; its `getOverriddenScreen()` is our `TitleScreen`, which is set back;
  - **its logo and splash widgets:** FancyMenu's `MixinTitleScreen` adds the Minecraft logo and splash back as widgets
    of its own whatever its settings (labelled `fancymenu.widgetified_screens.title_screen.logo` and `.splash`), so
    `ScreenEvent.Init.Post` removes those two. Its branding and Realms-notification widgets stay: they stand in for
    vanilla's, which FancyMenu cancels.
- **Checking it:** the client-mods check with FancyMenu and its two libraries (Konkrete, Melody) as `-PclientMods`,
  `-PcheckMods=fancymenu`, and `-PclientConfigs=<a modpack's config/fancymenu folder>` to bring a real layout (copied
  whole into the check's `config/`). At the title shot it asserts FancyMenu doesn't customize the screen and none of its
  logo or splash widgets are on it. Run it once with a layout on the title screen and once with an
  `overridden_screens` entry for `net.minecraft.client.gui.screens.TitleScreen`.
- **What the December 2026 run showed** (FancyMenu 3.9.14 with All the Mods 10's layout): before, ATM10's menu replaced
  ours; after, our eclipse title is whole with both the layout and the override, and FancyMenu still customizes every
  other screen.

## Ragdoll Reactions (Sable Player Ragdoll)

Ragdoll Reactions (Leonardoinc22, 0.7.0) knocks players and mobs into Sable Player Ragdoll's physics ragdolls when the
world throws them: crashes, explosions, heavy hits, hard landings, lightning, and an "Impact" trigger that samples each
player's horizontal speed after every Sable physics tick and ragdolls a jump or drop of a few blocks a second within
three ticks, once the client's own acceleration report agrees. It skips riptide, elytra and creative-style flight
(`abilities.flying`), bounce blocks and Create's ropes. Its licence forbids redistribution; it is optional and not on our
classpath. The tester's pack `HeroesEvolved_Pack1.0` has it.

- **One guarded class, `compat/ragdoll/RagdollLink`,** reaches it by name, with a `broken` flag that logs once:
  `ownMove(player, ticks)` calls its public `dev.leo.ragdollreactions.physics.ReactionSuppressions.suppress(ServerPlayer,
  long gameTime, int ticks)` (the clock is the player's level's game time, which its trigger reads), which also makes
  its Impact trigger drop the player's motion samples, so a move is never measured. Its Explosion trigger honours the
  same hold, so a dodge through a blast doesn't ragdoll either; heavy hits, falls and lightning still do. Without the
  mod (`ClassNotFoundException`) it stays quiet and does nothing. `held(player)` answers either way (tests).
- **What triggered it:** every fighting-style dash (`combat/StyleMotion`); see
  [fighting-styles.md](fighting-styles.md). Read a jar like this with `javap -p -c` in a scratch folder: the trigger's
  checks, its config defaults and its public hooks are all in the bytecode.
- **Being put somewhere holds it off too** (`mixin/PutSomewhereMixin`, December 2026): a scene, a command or a wall that moves a player a
  few blocks in one tick looked like a crash to its Impact trigger, which threw them off the spot 5 times in 32. Every
  `ServerGamePacketListenerImpl.teleport` of more than a block now calls `ownMove(player, PUT)`, so no scene has to ask.
  Walking through a breach or the shop's door on the player's own client isn't a `teleport`, so `vibe/Passage.follow` asks itself.
- **Checking it in production:** game tests can't load it (Sable is a physics engine), so the modpack check does it.
  When `RagdollLink.present()`, `uitest/ClientModsCheck.ragdollCheck` (after the menus) has the Pyrokinesis player
  dodge left, right and back, failing if Sable Player Ragdoll's `RagdollAPI.isRagdolled` turns true, then shoves them
  1.5 blocks a tick with nothing holding the mod off and fails unless that ragdolls (the control: without it, a quiet
  first half proves nothing). Dodges go first because the mod won't ragdoll the same player again for `cooldownTicks`
  (60 in the tester's pack). Run `py -3 tools/modpack-check.py "<HeroesEvolved_Pack1.0 instance>" --no-drill`.
- **Ragdolls in slowed time: `compat/ragdoll/RagdollTime`,** the one guarded class for Sable and Sable Ragdolls
  (`RagdollLink` stays Ragdoll Reactions'). `HeroesEvolved`'s constructor calls `RagdollTime.init`, which finds
  `ForgeSablePrePhysicsTickEvent` by name and adds a listener with `NeoForge.EVENT_BUS.addListener(priority, false,
  Class, Consumer)` (a class we can't name at compile time), plus method handles for the sub-level container, poses,
  `RigidBodyHandle` (`getLinearVelocity`, `addLinearAndAngularVelocity`, `teleport`) and
  `RagdollAPI.isRagdollSubLevel` (asked with an id by older versions and with the part by 0.8.1: `RagdollTime.asks` takes either); mob ragdolls keep their parts in `MobRagdollAssembly.isRagdollPart`, asked
  separately and dropped alone if it changes. Sable posts the event before every substep (`substepsPerTick`, dt
  0.05 / n) on the server thread; the listener checks that and returns at once with no field live. The full modpack
  check only asks that the link loaded; `py -3 tools/modpack-check.py "<instance>" --ragdoll-time` checks the ragdolls
  themselves on a superflat world with a Space-Time player and nothing else (about two minutes, against a normal
  world's generation; the user asked for it, December 2026). It hangs a playerless ragdoll
  (`RagdollAPI.spawnPlayerless`) nine blocks up and fails unless it holds still in Freeze, falls in Between
  Seconds with 1/interval² of its free acceleration (1/411 measured against 1/400 at 1 in 20), and falls freely after
  (`ClientModsCheck.ragdollTime`). Measure the torso's speed (`currentVelocity`, blocks a tick), not its height: the
  body turns slowly about its centre, and the torso "rose" 0.17 blocks while the ragdoll fell. Two traps from its
  first runs: switching the check's Pyrokinesis player to Space-Time started the Space-Time awakening, which took the
  player away and ended the field (mark the intro seen first, or start as Space-Time), and a field read at the
  player's place missed the ragdoll once they had moved (read it where the ragdoll hangs).
  Its first run there (December 2026) loaded the pack and then never reached the title screen: something the pack shows
  first stood in front of it, and nothing said what. The check now logs the screen it is waiting behind every 30 s;
  teach it to pass that screen (as it does the accessibility one) before trusting a result from this pack.

## Other mods' mixins

- **Never `@Redirect`.** Two mods redirecting the same call is a hard failure, and with `"defaultRequire": 1` our
  injector failing to find its target crashes the game at launch. Use MixinExtras (bundled with NeoForge), whose
  injectors chain with each other and with other mods' redirects:
  - skip a void call: `@WrapWithCondition` returning false (`TitleScreenMixin` hides the logo and splash);
  - change a call: `@WrapOperation` and call `original` (`TitleIconButtonMixin`, `TemporalParticleEngineMixin`,
    `EndCrystalBattleMixin`);
  - change a value read: `@ModifyExpressionValue` (`TemporalWeatherMixin`'s tick counter); an argument: `@ModifyArg`
    (`EndFightBattleMixin`).
  The November 2026 pass replaced all eight `@Redirect`s this way.
- **`@Overwrite` is the same problem, worse.** We have none; keep it so.
- **Another mod's `@Overwrite` stops our injectors in that method too, whatever `require` says.** Mixin refuses to
  inject into a method a mixin of the same or a higher priority has overwritten ("cannot inject into ... merged by
  ..."), and that is a hard error, not a missed target. All the Mods 10 + Aeronautics hit it twice (December 2026):
  Sodium overwrites `LevelRenderer.setupRender` (`CameraSectionsMixin`, a crash at launch) and Sable overwrites
  `PlayerList.broadcast` (`TemporalSoundMixin`, a failed mod load). Two answers:
  - **raise our priority** above theirs when their new body still has our target (`checkPriority` lets a mixin of
    higher priority inject into an overwritten method): `TemporalSoundMixin` at 1100, since Sable's body still sends
    each packet through `connection.send`;
  - **leave our mixin out** when that mod is installed and does the job itself: `HeroesMixinPlugin.REPLACED_BY`
    (`IMixinConfigPlugin.shouldApplyMixin`, reading `FMLLoader.getLoadingModList()`), as `CameraSectionsMixin` is
    under Sodium or Embeddium, whose section graph already searches from the camera (and `CloudShaderMixin`, since
    they draw clouds themselves). `HeroesMixinPlugin.NEEDS` is the reverse: a mixin into an optional mod's own
    classes (`CreateSkyShaderMixin`, `CreateSkyFrameMixin`, `VoiceGroupHudMixin` into Simple Voice Chat, `UltimineHudMixin` into FTB Ultimine, `remap = false`) applies only when that mod is
    loaded ([sky.md](sky.md)).

  `py -3 tools/find-mixin-clashes.py "<instance>/mods"` reads our mixins and every `@Overwrite` in a pack's jars
  (nested ones too) and prints each clash, handled or not, before you spend ten minutes launching the pack.
- HEAD, TAIL and RETURN `@Inject`s are safe; an `INVOKE`/`FIELD` target is where another mod can get there first.

## Modpacks

A big pack breaks the mod in ways no single other mod does, so check it in the pack before telling a player it works.
All the Mods 10 + Aeronautics (ATM10A, about 450 mods, December 2026) found two launch failures, both other mods'
`@Overwrite`s (see "Other mods' mixins" above), and is the pack to repeat this on.

- **Check a pack in production, never in a moddev run.** A dev run of ATM10A failed three times for reasons a player
  never meets: moddev passes log4j its config as a Windows path, which Create: Numismatics feeds to `URI.create`;
  moddev recompiles Minecraft, which renumbers lambdas, so Accessories' mixin on `lambda$createEntityRenderers$26`
  found nothing; and Jade asserts every plugin's config translations only when `isDevEnv()`, and three of the pack's
  plugins lack them. Fixing those one by one in the init script is a chase with no end. Instead:
  1. `./gradlew modpackCheckJar --init-script tools/modpack-check.init.gradle` builds the mod as it ships plus the
     uitest drivers (inert unless their flags are set), and gathers the required mods we take from Gradle's cache.
  2. `py -3 tools/find-mixin-clashes.py "<instance>/mods"` finds overwrite clashes in a minute.
  3. `py -3 tools/modpack-check.py "<CurseForge instance folder>"` builds the launch command from the instance's own
     NeoForge version JSON (and its parent, with Mojang's rules) in the CurseForge install, copies the pack's configs,
     scripts and mods (never `saves` or the player's `local`) into `build/modpack-check`, adds our jar and any
     required mod the pack lacks, and runs `ClientModsCheck` with `heroes.check.world=normal` and
     `heroes.check.everypower`: a normal world with the pack's generation, every base action of every power
     (`EveryPowerDrill`, shared with the multiplayer check) and an Eclipse. It prints the check's lines, our mixin
     warnings and every exception that runs through our package, and exits 1 on a crash or a FAIL.
- **A pack ships its own NeoForge.** Ours needs 21.1.242 or later; ATM10A runs 21.1.265. A pack's mods may need a
  newer one than our dev runs use (daffasarsenal needs 21.1.256), which is another reason to launch the pack's own.
- **Required mods a pack lacks are the player's to add.** ATM10A has TaCZ, JEI and Jade but not Simple Voice Chat,
  Simple Radio or Lexiconfig; the player doc ([multiplayer.md](../multiplayer.md)) says so.
- **What the pack's mods can do to Sylar** (`uitest/SylarPackTraps`): `py -3 tools/modpack-check.py "<instance>"
  --sylar-traps --stages direct,items,others` uses every pack item with a use of its own on him in a real duel, with a second
  fighter there, and fails if he is gone, seated, led, switched off, resized, sent away or stands still. `spells`, `amulets`
  and `effects` go the same way; blocks try husks first (`--stages blocks,sylar`). `--only` and `--skip` take patterns of
  ids; `sylar-pack-traps/now.txt` in the game folder names what was being tried when a run dies. Lessons:
  - A second player must be a plain `ServerPlayer`, not a `FakePlayer`: Apotheosis looks a fake one up for ever.
  - Teach Iron's Spells every spell at once and unsent. It writes the set out on the network's thread, and one learned
    meanwhile throws the player out of the world.
  - He leaves when the duel's six minutes are up and brings decoys in his second phase; neither is a mod's doing.
  - The pack's copy of the jar is a hard link: never rebuild `modpackCheckJar` while the pack copy runs.
  - Skip what is only for debugging: `--skip 'copycats:|recipebook_never|ae2:debug_'` (Applied Energistics' cube
    generator fills the world until the game is out of memory). `--done <an earlier results.tsv>` goes on from a run that
    died: blocks already in it aren't put down again, and those that held a husk go straight to him.
  - A failure's last column says how he stood (what his feet are in, whether he had a way to go): read it before the code.
- **The End fight as a crowd** (`endgame/CrowdCheck`): the multiplayer check with `-PcheckOnly=crowd -PcheckPlayers=4` and
  three companions (`-PcheckName`), each a real game. It needs about 16 GB free, so run nothing beside it. December 24,
  2026, on the user's computer: 3 to 7 ms a server tick (39 at most) and no client under 39 frames a second. Every companion needs a
  power nobody else has (`COMPANION_POWERS`), or the End turns them away. Before asking him for a move, end what he is
  doing by himself (`CrowdCheck.waits`), and never kill a player with a blow so big that it breaks their armor.
- **All of Chapter One with real players** (`reborn/ChapterCheck` on the server, `reborn/ChapterCheckClient` in each game): the multiplayer
  check with `-PcheckOnly=chapter -PcheckPlayers=4` on both runs, `-PcheckSize=400x300` for the companions. Four people cross with four
  old powers and the story is played from the landing to its end: the games read and answer every box themselves, one is left
  behind at each scene (and must be asked along), one dies in a mission, walls are torn, the Navigator and the Director fought.
  A beat that lasts over 9,000 ticks fails with what the story was waiting for, and the run goes on from the next one. Run it after
  changing any beat, objective or film of the chapter. `-PcheckFrom=<beat>` (`barn`, `ship`), on every
  run, plays on from one beat in the world the last run left: nothing is staged then, and the people come back where they were.
- **All of Chapter Two with real players** (`reborn/SecondCheck`, played by `ChapterCheck`): the same, with `-PcheckTwo=true` as well, or
  `-PcheckFrom=done` in a world an earlier run landed in, which saves the fall. The four have the powers its quests ask for, at Power Level 20. They are only taken where the Journal sends them, the
  hour is brought on and whoever has to be beaten is struck; parts that wait for people's own hands (his rooms in the lighthouse, the street's houses,
  the shield) are given a while as they are, then ended from the console, so every scene still comes from the story's own step.
- **How smoothly a film plays** (`cutscene/FilmPerf`): `py -3 tools/modpack-check.py "<instance>" --films
  chapterthree*4,chapterfour*4,plunge,greeting,death --label after --shaders off`, the same with `--jar <an older check jar>
  --label before`, then `py -3 tools/film-perf.py before after`. Read `moves` first: the frame rate can be 341 while the
  camera changes place ten times a second, which is what a player calls lag. When another game runs on the computer the
  frame rates mean little: compare `work`, the render thread's own processor time a frame. `<film>.stalls.txt` says what each
  frame over 45 ms was in the middle of, by stack; the `.jfr` beside it says what the rest went on (`film-perf.py <label> --stacks`).
  Films are named with commas between them. `--shots 4` photographs every fourth tick, and `FILM_PERF_BODY` lines in `logs/latest.log` say who
  went down on all fours and which block took their room to stand.
  Take the numbers you report with `--no-recording`: Java's recorder stops the game for 100 ms every 10 s or so by itself.
- **What the tester's pack taught about films (December 2026, 293 mods, a world of 26 million ticks):** the lag was the clock
  ([story-and-scenes.md](story-and-scenes.md), `FilmClock`), a mesh built on one core and files read mid-film
  ([kit-design.md](kit-design.md), "Keeping it cheap"). Not ours, but in every number: spark's background profiler
  (`config/spark/config.json`, `backgroundProfiler`, on by default) stops the whole game a hundred times a second to look at
  every thread, 2 to 4% of the time and more when the computer is busy.
- **What a pack weighs, and whose weight it is** (`uitest/PackPerf`): `py -3 tools/modpack-check.py "<instance>" --perf <save>` opens
  a world in the copy's `saves` (put a copy of the user's there first, never the real one), stands in it, flies over new land and opens
  the inventory. Frames, server ticks and memory go to `pack-perf/report.txt`; `java tools/PackWeight.java <part>.jfr --apart src/uitest/java`
  says which mod the time and the garbage are, on each thread; `--heap` with `tools/HeapOwners.java <dump> <classes.txt>` whose the memory is.
  - **Leave a suspect out before you name it** (`--without '^diorama'`, `--set 'file::pattern::new'`: the copy only). A profile said a map mod
    took 5% of the frame, and without it the town went from 88 to 122 frames a second: what it does to the caches and the graphics card is
    in nobody's samples. A web server that kept a whole core busy cost no frames at all.
  - Two runs of the same thing differ by 3%. Turn backups off (`simplebackups-common.toml`), and compare runs from a fresh copy of the world.
  - **`System.gc()` skips a collection while native code holds an array,** and says nothing: 7.5 GB "kept" was 5.2. Take the least of several.
  - A handler wrapped round the game's own call isn't what that call costs: charge the innermost frame that isn't such a wrapper.
  - December 25, 2026, 293 mods, 8 GB: 5.2 GB kept in a town, 4.0 of it at the title screen (block states and models), 20 ms a server
    tick. 10 GB instead of 8 changed nothing.
- **Before a mod leaves a pack:** `py -3 tools/pack-needs.py "<instance>/mods" <ids>` says who requires it (types are written in
  capitals too: a check that missed that said Moonlight could go, and the game stopped while loading), then start the copy with
  `--without '<files>'`. Its error screen waits for ever: the run only ends when you stop that game, and Crash Assistant's window with it.
- **The force field against a pack** (`forcefield/FieldPackCheck`): `--field items,spells,scrolls,amulets,shots,guns,bombs,machines,arm,beside,put,planes,quiet`
  tries everything the pack has at somebody's wall, one line each in `field-pack/trials.tsv`. `--wall none` is the same with no wall and
  `--wall far` with one a hundred blocks off: a thing counts as stopped only if it does something with `none`, and `far` has to come out as `none`.
  - **What a player does must be that player's turn** (`Act.by`), as a packet's is. Called straight from the end of the server's tick it is
    nobody's, and four things that the wall stops seemed to get through.
  - Give things time (`--least 240`): a spell's debris was still digging inside when the next thing was tried, which was blamed for it.
  - A spell given by command may do nothing where its scroll, learned and used by packet, does (`scrolls`).
  - The game runs faster than normal between trials. A mod that digs for so many real milliseconds a tick, or kills from a thread of
    its own (Industrial Foregoing's infinity nuke: 37 seconds), is cut short by that and looks harmless: such a trial runs `real`.
  - The one who tries it all must live and stay. Killed by that nuke, or taken away by a recall spell, the player leaves no one to keep
    the land loaded: the wall is "down", the cows "gone", and every trial after it is worth nothing.
  - Before a machine works, somebody outside has just used that mod (`Act.going`): the wall then takes the mod's own clock for theirs,
    and what it does inside for those who live there must still be what it does with no wall.
  - Project Explosive's nukes last, in a run of their own (`--only projectexplosive`).
- **Another mod may copy the frame's depth into its own target,** which fails, with a line in the log each time, once ours has
  a stencil (`RenderTarget.enableStencil`, which a breach's window needs, and it stays). Weather Glass does it four times a
  frame whenever it rains: 84,000 "Depth formats do not match" in one evening. `mixin/DepthCopyMixin` gives the copy a
  stencil too. To find who makes any OpenGL error: `--gl-errors` (add `--rain`), which prints each with its stack.
- **Crash Assistant** (in ATM packs) leaves its window open after a crash, holding files in the game folder's `local`;
  close it before running the check again.
- **What ATM10A showed once both fixes were in (December 2026):** 510 mods load with ours in about three minutes, the
  log says `leaving out CameraSectionsMixin: sodium replaces ...`, our title screen keeps the pack's FancyMenu menu
  out, all 100 base actions fire without an exception (73 succeed), an Eclipse runs, and no mixin warning of ours
  appears. Which actions a run refuses (no target, no ground, nothing to copy) varies between two plain multiplayer
  checks as much as between them and the pack, so compare exceptions and photographs, not refusals.
- **A pack's spawn is not a test range.** ATM10A spawns in a village; with walls between the player and the zombies,
  Telepathy found "no mind there" and Hydrokinesis's funnel hit a roof. In a normal world `ClientModsCheck.field`
  clears an open field first and puts the player back in its middle before each power, and the client holds its clock
  while "Loading terrain" is up, since a big pack takes seconds to load the world the prologue skip sends you to.

## The Discord link (players online)

`discord/DiscordLink` shows the player count in Discord through a bot the server's owner makes (December 2026; player
page [discord.md](../discord.md)): the bot's status, and optionally a voice channel's name. It is built into the mod,
not a separate bot program, because the user's worlds are also hosted from someone's game (LAN, Essential), where
there is no address for an outside bot to ask and nowhere to keep one running.

- **A secret never goes in a SERVER config.** NeoForge sends SERVER configs to every player who joins, token and all.
  The token lives in its own COMMON file, `config/heroesevolved-discord.toml` (`DiscordSettings`), registered with
  `registerConfig(COMMON, spec, fileName)`: FML takes several configs of one type as long as the file names differ.
  NeoForge watches the file, so a token pasted in while the server runs is used within seconds. `Values.toString`
  hides the token, and nothing logs it.
- **No network on the server thread.** The server thread reads the settings and counts players once a second and
  posts a `Snapshot` record; one daemon thread (`DiscordLink.Worker`) owns the connection and every call, and compares
  snapshots, so nothing is sent unless something changed. With no token there is no thread at all.
- **No library: the JDK's own `java.net.http`.** The gateway is a `WebSocket`; `DiscordGateway` is the protocol alone
  (hello → identify with zero intents and the status already in it, heartbeats with the last sequence number, op 3
  status changes, op 7/9 reconnects, close codes that mean "never retry" in `refusal`), with no socket or clock, so
  tests feed it Discord's messages as strings. Three traps: a `WebSocket` takes one message at a time (queue each send
  behind the last); text frames can arrive in parts (`onText`'s `last`); and the first message can beat
  `buildAsync`'s completion, so the socket is taken from `onOpen`, which the listener always calls first. A
  generation number makes callbacks from an old connection harmless.
- **Discord's limits shape it.** A channel may be renamed twice every ten minutes, so renames are at least
  `RENAME_GAP` (five minutes) apart and catch up with the latest count; a 429's `retry_after` is obeyed. The status
  changes freely. Failures back off from 5 s to 5 min; a refused token (4004, REST 401) or missing permission stops
  trying until the settings change or an operator presses Reconnect.
- **A single-player world never reports itself.** It reports on a dedicated server, or once an integrated server is
  published (Open to LAN, Essential); the game-test server is neither, so the suite never connects.
- **Stopping:** the worker names the channel offline and closes the socket with 1000, so Discord shows the bot offline
  at once rather than after its heartbeat lapses; the server thread waits at most a few seconds for it.
- **Tests** (`DiscordLinkGameTests`) never reach the internet: the gateway is fed strings, renames go to a local
  `com.sun.net.httpserver.HttpServer` with `DiscordLink.api` pointed at it, and the real worker is run with the status
  off. To check against the real Discord, run the worker once with a fake token: the gateway must close with 4004
  (not 4002, which would mean our identify didn't decode) and REST must answer 401. That passed in December 2026; a
  real token's status and rename were not seen by us, only by the user.

## The checks

| Command | What it proves |
| --- | --- |
| `./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle` | every test, plus no client class loaded on the server (the tracer) |
| `./gradlew runServer --init-script tools/multiplayer-check.init.gradle`, then (once it logs `Done`) `./gradlew runClient --init-script tools/multiplayer-check.init.gradle` | a real dedicated server and a real client: the server (`uitest/MultiplayerCheckServer`) gives the joined player every power in turn and fires each base action at three still zombies, then runs an Eclipse, a group dialogue with a stand-in (the client hands the lead over and back, then presses through), then every menu of Claire's and Peter's talks at home walked from the server (Claire freed beside the player and Peter brought to them, both reset after), Puppet (the client walks a held zombie and a shove sent to it must come back as its steps) and a Vibe breach (the client photographs it and checks its far side's grass is green, not black); every packet crosses the network. Fails on any disconnect, a step that throws, or a client class on the server. Report: `build/multiplayer-check/server/multiplayer-check-server.txt`; photographs: `build/multiplayer-check/client/screenshots`. Working on breaches, add `-PcheckOnly=breach` to the server run: the breach step alone, about a minute instead of the whole drill (no meteors); on the dialogue box, `-PcheckOnly=dialogue`; on Electrokinesis's Charge sync, `-PcheckOnly=charge` (give it to the client run too, so it doesn't wait for a breach); on Sylar's grip and drain, `-PcheckOnly=drain` (both runs too); on Space-Time's wheel between speeds and Trade Places' snap (`TimeSpeedInputPayload` up, `SnapBodyPayload` down), `-PcheckOnly=time` (both runs); on a village's mayor and its golden statues (`MayorPayload` and the statue's synced likeness), `-PcheckOnly=mayor` (both runs); on lives in the great fights and the Asylum (`BossLivesPayload`, the last light, the Asylum's own dimension with Hiro, and out again), `-PcheckOnly=lives` (both runs); on a chapter's title over a real trip to the past (`ChapterTitlePayload` down to stand by, `FilmReadyPayload` up once this client has loaded, and the whole film with no loading screen over it), `-PcheckOnly=titles` (both runs); on the Journal's objectives (`ObjectivesPayload` down with its toast, `ObjectiveActionPayload` up for Claim and Track), `-PcheckOnly=objectives` (both runs); on a push that lasts (`ImpulsePayload`: the server sends a tide's worth of small pushes and passes only if the client it never moved itself drifts 5 to 18 blocks along them), `-PcheckOnly=impulse` (both runs); on the End fight (the Dragon woken over the player, its Riftwings and their spit reaching the client, Wing Gale's push measured on the client, Talon Snatch's carry measured from the carried client's own view: how far from the talons it draws them and how evenly its camera moves each frame, then Breath Maelstrom and home), `-PcheckOnly=dragon` (both runs; `uitest/endgame/EndgameCheck` reaches the fight's package-private parts; the carry passes within 2 blocks of the drawn talons, with at most a tenth of frames still and no step over five times the average, leaving out the catch's own tick and the frame after the check's photograph); on the story after the way back (Claire's call in the dialogue box over the HUD, `multiplayer-claire-call-box.png`, and its breach, her cage, spool, drink and cut in a real Wither fight through `uitest/wither/ClaireCheck`, her talk and landing, then the sun struck from the console's `EruptionPayload` (eleven photographs, `multiplayer-eruption-*.png`, and its watcher kept safe) and the solar flare's `FlarePayload` through its storm, its last hours with no heat, a night of auroras and the hit with its heat, to its clearing, each photographed: `multiplayer-claire-*.png`, `multiplayer-flare-*.png`), `-PcheckOnly=story` (both runs); on 2.0 part one (the Dragon woken and brought down by the console, its fall and change into Sylar, his fight finished by the console, the last cut with the real player given Space-Time and Hiro's sword (`LastCutPayload`: the client's film must begin, the player blinks to his front, the blade heats red and bursts, throwing them at least 2 blocks back, the hilt in their hand and the wound drawn on the client: `multiplayer-hole-cut/red/burst/wounded.png`), his last words, the black hole opening, its inrush tearing things from the pack and the client dragged back then swept off their feet (`multiplayer-hole-inrush/swept.png`), held as a spectator before the End is eaten (`HoleEatPayload` reaching the client, whose blocks must fly: `multiplayer-hole-eating.png`; the server waits for the last block, however long the island takes), with power and level untouched, `HeldPayload`'s film on the client, its word that the film is over (`CrossReadyPayload`), the crossing into the new world with the power gone, the fall and the strike (`LandfallPayload`), then the console undoing the crossing, hilt kept: `multiplayer-hole-*.png`), `-PcheckOnly=hole` (both runs; `uitest/endgame/EndgameCheck` reads the stage); on Volume Two, Chapter One (the tracker's line and the Journal's page at every beat, the dark across the ship's bow, and a showing of each of its six films, `multiplayer-reborn-*.png`; `uitest/reborn/RebornCheck`), `-PcheckOnly=reborn` (both runs); on each of the new world's powers (each at Level 30 with its whole tree: every core move and every active skill fired, Lodes, Daylight, shards and bark reaching the client, and each ride started by the client's own request, `multiplayer-ride-<power>.png`; Worldwalking walks in the old land instead, then draws the broken blade on Hiro's hilt and uses its five keys), `-PcheckOnly=newpowers` (both runs; add `-PcheckPower=overgrowth`, or another of them, to both for that one alone); on what players see of each other in a film (two of them watch "NO!"; the second moves the mouse, skips it and walks off, and every tick each screen says how far off everybody's head, body, eyes and place are, `multiplayer-heads-*.png`; `uitest/reborn/HeadsCheck`), `-PcheckOnly=heads` (all three runs: `-PcheckPlayers=2` for the server, `-PcheckName=HeroCheck2` for the second client). With more players: give the server run
`-PcheckPlayers=3`, start the lead's client as usual, then two more clients a minute apart with `-PcheckName=HeroCheck2`
and `-PcheckName=HeroCheck3` (each its own game folder, `build/multiplayer-check/client-<name>`, and a 2 GB heap); the
server waits for all three, gives the others powers of their own (Pyrokinesis, Hydrokinesis), puts them in the End
beside the lead and follows each through the last cut, the inrush, being held, the crossing, the strike and lying in
their crater, checks everyone landed on their own (`TOWN_NEVER_NEARER` from the nearest other), and undoes every crossing. Each extra
client checks its own view (the cut's film with someone else holding the blade, the brace, the sweep, the film, the
fall, the come-round). Three clients and a server fit in 16 GB. Test what a change touches |
| `./gradlew runClient --init-script tools/client-mods-check.init.gradle -PclientMods=... -PcheckMods=...` | the mod next to client mods you supply (Essential, FancyMenu); `-PclientConfigs=<folders>` brings their configs, such as a modpack's FancyMenu layout |
| `./gradlew modpackCheckJar --init-script tools/modpack-check.init.gradle`, then `py -3 tools/modpack-check.py "<instance>"` | a real modpack (ATM10A) launched as its launcher would, with our mod as a jar: it loads, makes a normal world, fires every power and runs an Eclipse ("Modpacks" above). Photographs: `build/modpack-check/screenshots` |
| `py -3 tools/find-mixin-clashes.py "<instance>/mods"` | no other mod `@Overwrite`s a method we inject into without our priority or `HeroesMixinPlugin` answering it |
| `./gradlew runClient --init-script tools/hosted-world-check.init.gradle -Prole=host`, then the same with `-Prole=guest` | a survival world hosted as Essential hosts it, for a second real client: each sees the other fly (started by the server and by the keys) and gesture, sampled every tick, and again after a resource reload; `-Plag=N` delays the guest's connection. Photographs: `build/hosted-world-check/<role>/screenshots` |

- **The drill must mark every awakening as seen, including Space-Time's own flag (December 2026).** `TimeIntroService.acquired`
  reads `TIME_INTRO_SEEN`, not `POWER_INTRO_HISTORY`, so granting Space-Time started the walkable Odessa scene: every
  Space-Time and Vibe action came back `CANNOT_USE` and the dialogue step failed with its speaker 128 blocks away.
  `EveryPowerDrill` sets both now.
- **A fresh game folder opens the accessibility onboarding screen, not the title screen.** A driver that waits for
  `TitleScreen` waits forever; `MultiplayerCheckClient` connects from whatever screen is up, and `ClientModsCheck`
  moves on to the title screen.
- **Two Gradle builds at once are fine** here: the server run and the client run each configure the same source set,
  and the second finds it compiled. The same holds for the hosted-world check's host and guest. Start each as its own
  background run and wait on both `preview-result.txt` files, not on a word in the log ("FAILURE" also matches a chat
  line about the stasis bunker).
