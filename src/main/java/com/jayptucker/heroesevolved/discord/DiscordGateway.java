package com.jayptucker.heroesevolved.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;

/**
 * Discord's gateway, as far as the link needs it: answer the hello by logging in, keep the heartbeat, and set the bot's
 * status. The bot asks for no intents, so Discord sends it nothing about anyone's messages. One object per connection.
 * <p>
 * It has no socket and no clock of its own ({@link DiscordLink} owns both), so game tests drive it with plain strings.
 * Everything here runs on the link's one worker thread.
 */
final class DiscordGateway {
    static final String URL = "wss://gateway.discord.gg/?v=10&encoding=json";

    private final String token;
    private final String presence;

    /** The heartbeat Discord asked for, in milliseconds; -1 until its hello. */
    long heartbeatMillis = -1;
    /** The last sequence number Discord sent, which every heartbeat carries back; null before the first. */
    private Integer seq;
    /** A heartbeat went out and Discord hasn't answered it yet. */
    private boolean awaitingAck;
    /** Logged in: Discord said READY. */
    boolean ready;
    /** The bot's name, from READY. */
    String user;
    /** Discord asked for a new connection (op 7) or forgot this session (op 9). */
    boolean reconnect;

    /** {@code presence} is the status to log in with ({@link #presence}'s {@code d}). */
    DiscordGateway(String token, JsonObject presence) {
        this.token = token;
        this.presence = presence.toString();
    }

    /** What to send back for one message from Discord (often nothing). */
    List<String> receive(String text) {
        JsonObject message;
        try {
            message = JsonParser.parseString(text).getAsJsonObject();
        } catch (RuntimeException error) {
            return List.of();
        }
        if (message.has("s") && !message.get("s").isJsonNull()) seq = message.get("s").getAsInt();
        int op = message.has("op") ? message.get("op").getAsInt() : -1;
        JsonElement d = message.get("d");
        switch (op) {
            case 10 -> { // Hello: log in. The link starts the heartbeat at heartbeatMillis.
                heartbeatMillis = d.getAsJsonObject().get("heartbeat_interval").getAsLong();
                return List.of(identify());
            }
            case 11 -> awaitingAck = false;
            case 1 -> { // Discord wants a heartbeat now; the timed ones carry on as before.
                return List.of(heartbeatMessage());
            }
            case 0 -> {
                if ("READY".equals(string(message, "t"))) {
                    ready = true;
                    JsonObject who = d.getAsJsonObject().getAsJsonObject("user");
                    user = who == null ? "the bot" : name(who);
                }
            }
            case 7, 9 -> reconnect = true;
            default -> {}
        }
        return List.of();
    }

    /** The next heartbeat, or null when Discord never answered the last one: the connection is dead and must be redone. */
    String heartbeat() {
        if (awaitingAck) return null;
        awaitingAck = true;
        return heartbeatMessage();
    }

    private String heartbeatMessage() {
        JsonObject beat = new JsonObject();
        beat.addProperty("op", 1);
        beat.add("d", seq == null ? JsonNull.INSTANCE : new com.google.gson.JsonPrimitive(seq));
        return beat.toString();
    }

    private String identify() {
        JsonObject properties = new JsonObject();
        properties.addProperty("os", System.getProperty("os.name", "unknown"));
        properties.addProperty("browser", "heroesevolved");
        properties.addProperty("device", "heroesevolved");
        JsonObject d = new JsonObject();
        d.addProperty("token", token);
        d.addProperty("intents", 0);
        d.add("properties", properties);
        d.add("presence", JsonParser.parseString(presence));
        JsonObject identify = new JsonObject();
        identify.addProperty("op", 2);
        identify.add("d", d);
        return identify.toString();
    }

    /** A status update to send once logged in (op 3). */
    static String update(JsonObject presence) {
        JsonObject update = new JsonObject();
        update.addProperty("op", 3);
        update.add("d", presence);
        return update.toString();
    }

    /** The bot's status: {@code text} as {@code activity}, green ("online") or yellow ("idle"). */
    static JsonObject presence(DiscordSettings.Activity activity, String text, boolean idle) {
        JsonObject game = new JsonObject();
        if (activity == DiscordSettings.Activity.CUSTOM) {
            game.addProperty("name", "Custom Status");
            game.addProperty("state", text);
        } else {
            game.addProperty("name", text);
        }
        game.addProperty("type", activity.type);
        JsonArray activities = new JsonArray();
        activities.add(game);
        JsonObject presence = new JsonObject();
        presence.add("since", JsonNull.INSTANCE);
        presence.add("activities", activities);
        presence.addProperty("status", idle ? "idle" : "online");
        presence.addProperty("afk", false);
        return presence;
    }

    /**
     * Why Discord closed the connection for good, or null if it's worth connecting again. These codes mean the same
     * login would be refused again: only a new token (or a fix on the Developer Portal) helps.
     */
    static String refusal(int code) {
        return switch (code) {
            case 4004 -> "Discord refused the bot token (4004). Copy it again from the Developer Portal (your application > Bot > Reset Token).";
            case 4010, 4011 -> "Discord wants this bot sharded (" + code + "); it is in too many servers for the link.";
            case 4012 -> "Discord no longer accepts this gateway version (4012); the mod needs an update.";
            case 4013, 4014 -> "Discord refused the bot's intents (" + code + ").";
            default -> null;
        };
    }

    private static String name(JsonObject user) {
        String name = string(user, "username");
        String tag = string(user, "discriminator");
        if (name == null) return "the bot";
        return tag == null || tag.equals("0") ? name : name + "#" + tag;
    }

    private static String string(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }
}
