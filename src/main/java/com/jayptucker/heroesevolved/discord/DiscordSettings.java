package com.jayptucker.heroesevolved.discord;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * The Discord link's settings ({@link DiscordLink}), in a file of their own, {@code config/heroesevolved-discord.toml},
 * because one of them is a secret. It is a COMMON config and must never become a SERVER one: NeoForge sends SERVER
 * configs to every player who joins, and the bot token would go with them. NeoForge reads the file again when it is
 * saved, so a token pasted in while the server runs is used within seconds.
 * <p>
 * Settings are read on the server thread only ({@link #read}) and handed to the link's worker as plain values.
 */
public final class DiscordSettings {
    public static final String FILE = "heroesevolved-discord.toml";
    public static final ModConfigSpec SPEC;

    static final ModConfigSpec.ConfigValue<String> TOKEN, STATUS_TEXT, CHANNEL_ID, CHANNEL_TEXT, OFFLINE_TEXT;
    static final ModConfigSpec.BooleanValue SHOW_STATUS, IDLE_WHEN_EMPTY;
    static final ModConfigSpec.EnumValue<Activity> ACTIVITY;

    /** Discord's limits: a status line and an activity name hold 128 characters, a channel name 100. */
    static final int STATUS_LIMIT = 128, CHANNEL_LIMIT = 100;

    /** How the bot's status line reads. CUSTOM shows the text alone; the others put a word in front of it. */
    public enum Activity {
        CUSTOM(4), PLAYING(0), WATCHING(3), LISTENING(2), COMPETING(5);

        final int type;

        Activity(int type) { this.type = type; }
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Shows how many players are online in Discord, through a bot you make yourself (docs/discord.md).",
                "Keep this file private: anyone with the token controls the bot.").push("discord");
        TOKEN = b.comment("The bot's token, from the Discord Developer Portal (your application > Bot > Reset Token).",
                        "Empty turns the link off. On a world hosted from your own game, the bot only reports once the world is open to LAN.")
                .define("botToken", "");
        SHOW_STATUS = b.comment("Show the player count as the bot's status (beside its name in the member list).")
                .define("showStatus", true);
        ACTIVITY = b.comment("How the status reads. CUSTOM shows the text alone; PLAYING shows \"Playing <text>\", WATCHING \"Watching <text>\", and so on.")
                .defineEnum("statusKind", Activity.CUSTOM);
        STATUS_TEXT = b.comment("The status text. {online} is players online, {max} the server's limit, {players} their names.")
                .define("statusText", "{online}/{max} players online");
        IDLE_WHEN_EMPTY = b.comment("Show the bot as idle (yellow) while nobody is on, and online (green) while anyone is.",
                        "When the server stops, the bot goes offline (grey).")
                .define("idleWhenEmpty", true);
        CHANNEL_ID = b.comment("Optional: the id of a voice channel to rename to the player count (right-click it in Discord > Copy Channel ID;",
                        "turn on Developer Mode under Advanced first). The bot needs Manage Channels there. Empty leaves channels alone.",
                        "Discord lets a channel be renamed only twice every ten minutes, so the name changes at most once every five.")
                .define("channelId", "");
        CHANNEL_TEXT = b.comment("The channel's name while the server runs. Same placeholders as statusText.")
                .define("channelName", "🟢 Online: {online}/{max}");
        OFFLINE_TEXT = b.comment("The channel's name once the server stops. Empty leaves the last count up.")
                .define("offlineChannelName", "🔴 Server offline");
        b.pop();
        SPEC = b.build();
    }

    private DiscordSettings() {}

    /** One reading of the settings. {@code token} is never printed anywhere. */
    record Values(String token, boolean showStatus, Activity activity, String statusText, boolean idleWhenEmpty,
                  String channelId, String channelText, String offlineText) {
        static final Values OFF = new Values("", false, Activity.CUSTOM, "", false, "", "", "");

        boolean on() { return !token.isEmpty(); }

        boolean channel() { return on() && !channelId.isEmpty(); }

        /** Why the channel id can't be one, or null. Discord's ids are 17 to 20 digits. */
        String channelProblem() {
            return channelId.isEmpty() || channelId.matches("\\d{17,20}") ? null
                    : "channelId \"" + channelId + "\" isn't a channel id (17 to 20 digits; right-click the channel > Copy Channel ID).";
        }

        @Override
        public String toString() { return "Values[token " + (on() ? "set" : "empty") + ", channel " + channelId + "]"; }
    }

    /** The settings now, or {@link Values#OFF} if the file isn't loaded (as on a client that joined someone else). */
    static Values read() {
        try {
            if (!SPEC.isLoaded()) return Values.OFF;
            return new Values(token(TOKEN.get()), SHOW_STATUS.get(), ACTIVITY.get(), STATUS_TEXT.get(), IDLE_WHEN_EMPTY.get(),
                    CHANNEL_ID.get().trim(), CHANNEL_TEXT.get(), OFFLINE_TEXT.get());
        } catch (RuntimeException error) {
            return Values.OFF;
        }
    }

    /** The token as pasted, without spaces, quotes or a leading "Bot " that some guides include. */
    static String token(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (t.length() > 1 && (t.startsWith("\"") && t.endsWith("\"") || t.startsWith("'") && t.endsWith("'")))
            t = t.substring(1, t.length() - 1).trim();
        if (t.regionMatches(true, 0, "Bot ", 0, 4)) t = t.substring(4).trim();
        return t;
    }

    /** {@code template} with its placeholders filled, cut to {@code limit} characters (never empty). */
    static String fill(String template, int online, int max, List<String> names, int limit) {
        String text = template.replace("{online}", Integer.toString(online)).replace("{max}", Integer.toString(max))
                .replace("{players}", names.isEmpty() ? "nobody" : String.join(", ", names)).strip();
        if (text.isEmpty()) text = online + "/" + max;
        if (text.codePointCount(0, text.length()) > limit) {
            int end = text.offsetByCodePoints(0, limit - 1);
            text = text.substring(0, end).strip() + "…";
        }
        return text;
    }
}
