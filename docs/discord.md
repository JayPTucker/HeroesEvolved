# Players online, in Discord

Heroes Evolved can show your Discord server how many people are playing, through a bot you make yourself. It runs
inside the Minecraft server, so there is nothing else to install or keep running, and it works the same on a dedicated
server and in a world hosted from your own game (Open to LAN or Essential's Host World).

What your Discord shows:

| Where | What it shows |
| --- | --- |
| The bot's status, under its name in the member list | **3/20 players online**. The dot is green while anyone plays and yellow (idle) while nobody does. When the server stops, the bot goes offline (grey). |
| A voice channel's name (optional) | **🟢 Online: 3/20** while the server runs, **🔴 Server offline** once it stops. |

Discord lets a bot rename a channel only twice every ten minutes, so the channel's name changes at most once every five
minutes (it catches up with the latest count). The bot's status changes within a couple of seconds.

## Setting it up

You need to be able to manage the Discord server, and to edit the Minecraft server's files.

1. **Make the bot.** Open the [Discord Developer Portal](https://discord.com/developers/applications), choose **New
   Application** and give it the name your members should see (for example "Heroes Server"). On the **Bot** page,
   press **Reset Token** and copy the token. Leave the three "Privileged Gateway Intents" off: the bot reads nothing.
2. **Invite it.** On the **OAuth2** page, under **OAuth2 URL Generator**, tick the scope **bot**, then the permission
   **View Channels**. Open the link it makes and pick your Discord server.
3. **Give it the token.** In the Minecraft server's folder, open `config/heroesevolved-discord.toml` (it appears after
   the server has started once with the mod) and paste the token between the quotes of `botToken`. For a world hosted
   from your own game, the file is in your game's own `config` folder. Save the file: the server reads it again within
   seconds, so you don't need to restart.
4. **Optional: a channel that shows the count.** Make a voice channel (text channels can't hold capitals, spaces or
   emoji). In its settings, under **Permissions**, add the bot (or its role) and allow **Manage Channels** and **View
   Channel** there. To keep it a sign only, deny **Connect** for @everyone. Then turn on **Developer Mode** in your own
   Discord settings (Advanced), right-click the channel, choose **Copy Channel ID**, and paste the number into
   `channelId` in the same file.

That's all. Within a few seconds the bot shows up online with the count.

**Keep the token secret.** Anyone who has it controls the bot. The file stays on the server and is never sent to
players. If the token gets out, press **Reset Token** again on the Bot page and paste the new one into the file.

## The settings

All in `config/heroesevolved-discord.toml`:

| Setting | Default | What it does |
| --- | --- | --- |
| `botToken` | empty | The bot's token. Empty turns the whole thing off. |
| `showStatus` | true | Show the count as the bot's status. |
| `statusKind` | `CUSTOM` | `CUSTOM` shows the text alone. `PLAYING`, `WATCHING`, `LISTENING` and `COMPETING` put "Playing", "Watching" and so on in front of it. |
| `statusText` | `{online}/{max} players online` | The status. `{online}` is players on, `{max}` the server's limit, `{players}` their names. Up to 128 characters. |
| `idleWhenEmpty` | true | Show the bot as idle (yellow) while nobody plays. |
| `channelId` | empty | The voice channel to rename. Empty leaves your channels alone. |
| `channelName` | `🟢 Online: {online}/{max}` | The channel's name while the server runs. Same placeholders, up to 100 characters. |
| `offlineChannelName` | `🔴 Server offline` | The channel's name once the server stops. Empty leaves the last count up. |

## Hosted worlds

A world in your own game only shows up in Discord once you open it to LAN or host it with Essential, so playing alone
never puts you on the board. While you play, the count is of everyone in your world, you included.

## Checking on it

Operators find it in the [admin menu](admin-menu.md), on the **Server** page, under **Discord link**: it reads **CONNECTED** or **NOT CONNECTED**,
says what the status and channel show, and explains anything Discord refused. **Update now** sends the count again (the
channel still waits for Discord's limit), and **Reconnect** logs in afresh after you fix the token or the bot's
permissions. The same from chat: `/heroesevolved discord`, `/heroesevolved discord update` and
`/heroesevolved discord reconnect`.

| What you see | What to do |
| --- | --- |
| Off: no bot token | Paste the token into `botToken` and save. |
| Discord refused the bot token | Copy the token again (Reset Token gives a new one), paste it, save, then press **Reconnect**. |
| The bot may not rename channel ... | Allow **Manage Channels** and **View Channel** for the bot on that channel, then press **Reconnect**. |
| Discord has no channel ... | Check `channelId` is the channel's id, not its name, and that the bot was invited to that server. |
| Not connected: couldn't reach Discord | The server can't reach the internet on port 443. Some hosts block it; ask yours. The link keeps trying. |
| The channel shows an old count | It changes at most once every five minutes; the console says when the next change comes. |
| The channel still shows the count after the server stopped | Discord refused the offline rename because the channel had just changed. It is put right at the next start. |
