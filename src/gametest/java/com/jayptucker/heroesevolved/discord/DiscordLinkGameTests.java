package com.jayptucker.heroesevolved.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.mojang.authlib.GameProfile;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The Discord link (discord/DiscordLink) without Discord: the gateway is fed Discord's own messages as strings, and the
 * channel renames go to a local stand-in for Discord's REST API. Nothing here reaches the internet.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class DiscordLinkGameTests {
    private static final String CHANNEL = "123456789012345678";

    @GameTest(template = "rewind_empty", batch = "discord")
    public static void gatewayLogsInKeepsItsHeartbeatAndSetsTheStatus(GameTestHelper h) {
        var g = new DiscordGateway("secret-token", DiscordGateway.presence(DiscordSettings.Activity.CUSTOM, "3/20 players online", false));
        List<String> hello = g.receive("{\"op\":10,\"d\":{\"heartbeat_interval\":41250},\"s\":null,\"t\":null}");
        h.assertTrue(hello.size() == 1, "Discord's hello is answered by logging in");
        JsonObject identify = json(hello.get(0));
        h.assertTrue(identify.get("op").getAsInt() == 2, "The answer is an identify (op 2)");
        JsonObject d = identify.getAsJsonObject("d");
        h.assertTrue(d.get("token").getAsString().equals("secret-token"), "It logs in with the token");
        h.assertTrue(d.get("intents").getAsInt() == 0, "It asks for no intents: the bot reads nobody's messages");
        JsonObject activity = d.getAsJsonObject("presence").getAsJsonArray("activities").get(0).getAsJsonObject();
        h.assertTrue(activity.get("type").getAsInt() == 4 && activity.get("state").getAsString().equals("3/20 players online"),
                "The login already carries the count as a custom status");
        h.assertTrue(d.getAsJsonObject("presence").get("status").getAsString().equals("online"), "Green while someone plays");
        h.assertTrue(g.heartbeatMillis == 41250, "The heartbeat Discord asked for is kept");
        h.assertFalse(g.ready, "Not logged in until READY");

        h.assertTrue(g.receive("{\"op\":0,\"s\":1,\"t\":\"READY\",\"d\":{\"user\":{\"username\":\"HeroBot\",\"discriminator\":\"0\"}}}").isEmpty(),
                "READY needs no answer");
        h.assertTrue(g.ready && "HeroBot".equals(g.user), "READY logs in and names the bot");

        JsonObject beat = json(g.heartbeat());
        h.assertTrue(beat.get("op").getAsInt() == 1 && beat.get("d").getAsInt() == 1, "A heartbeat carries the last sequence number");
        h.assertTrue(g.heartbeat() == null, "A second heartbeat with no answer to the first means the connection is dead");
        g.receive("{\"op\":11}");
        h.assertTrue(g.heartbeat() != null, "Discord's answer lets the heartbeat go on");
        g.receive("{\"op\":11}");
        List<String> asked = g.receive("{\"op\":1,\"d\":null}");
        h.assertTrue(asked.size() == 1 && json(asked.get(0)).get("op").getAsInt() == 1, "A heartbeat Discord asks for goes at once");
        h.assertTrue(g.heartbeat() != null, "and doesn't count as an unanswered one");

        h.assertFalse(g.reconnect, "No reconnect yet");
        g.receive("{\"op\":7,\"d\":null}");
        h.assertTrue(g.reconnect, "op 7 asks for a new connection");
        h.assertTrue(g.receive("not json").isEmpty(), "A garbled message is ignored");

        h.assertTrue(DiscordGateway.refusal(4004) != null && DiscordGateway.refusal(4014) != null, "A refused token or intents stop the retries");
        h.assertTrue(DiscordGateway.refusal(4000) == null && DiscordGateway.refusal(1001) == null && DiscordGateway.refusal(-1) == null,
                "Other closes are worth connecting again");

        JsonObject update = json(DiscordGateway.update(DiscordGateway.presence(DiscordSettings.Activity.PLAYING, "0/20 online", true)));
        h.assertTrue(update.get("op").getAsInt() == 3, "A status change is op 3");
        JsonObject presence = update.getAsJsonObject("d");
        JsonObject playing = presence.getAsJsonArray("activities").get(0).getAsJsonObject();
        h.assertTrue(presence.get("status").getAsString().equals("idle") && presence.has("since") && !presence.get("afk").getAsBoolean(),
                "Idle while nobody is on, with Discord's required fields");
        h.assertTrue(playing.get("type").getAsInt() == 0 && playing.get("name").getAsString().equals("0/20 online") && !playing.has("state"),
                "Playing puts the text in the activity's name");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "discord")
    public static void textFillsItsPlaceholdersAndKeepsDiscordsLimits(GameTestHelper h) {
        h.assertTrue(DiscordSettings.fill("{online}/{max} players online", 3, 20, List.of("a", "b", "c"), 128).equals("3/20 players online"),
                "The default status reads as a count");
        h.assertTrue(DiscordSettings.fill("On: {players}", 2, 20, List.of("Ana", "Bo"), 128).equals("On: Ana, Bo"), "{players} lists names");
        h.assertTrue(DiscordSettings.fill("On: {players}", 0, 20, List.of(), 128).equals("On: nobody"), "and says nobody when empty");
        h.assertTrue(DiscordSettings.fill("   ", 4, 10, List.of(), 128).equals("4/10"), "An empty template still shows the count");
        String longName = DiscordSettings.fill("🟢 " + "x".repeat(200), 1, 2, List.of(), DiscordSettings.CHANNEL_LIMIT);
        h.assertTrue(longName.codePointCount(0, longName.length()) == DiscordSettings.CHANNEL_LIMIT && longName.endsWith("…")
                && longName.startsWith("🟢"), "A long name is cut to Discord's limit without splitting the emoji");

        h.assertTrue(DiscordSettings.token("  Bot abc.def.ghi  ").equals("abc.def.ghi"), "A pasted \"Bot \" prefix is dropped");
        h.assertTrue(DiscordSettings.token("\"abc.def\"").equals("abc.def"), "Quotes pasted with the token are dropped");
        h.assertTrue(DiscordSettings.token(null).isEmpty(), "No token is off");

        var values = values("secret-token", true, CHANNEL);
        h.assertFalse(values.toString().contains("secret-token"), "The settings never print the token");
        h.assertTrue(values.channelProblem() == null, "A real channel id is accepted");
        h.assertTrue(values("t", true, "general").channelProblem() != null, "A channel name instead of an id is caught");
        h.assertFalse(values("", true, CHANNEL).channel(), "No token, no channel renames");

        h.assertFalse(DiscordLink.reporting(false, false), "A single-player world never reports itself");
        h.assertTrue(DiscordLink.reporting(false, true), "A world opened to LAN does");
        h.assertTrue(DiscordLink.reporting(true, false), "A dedicated server always does");
        h.assertTrue(DiscordLink.time(1_500).equals("2 s") && DiscordLink.time(4 * 60_000 + 50_000).equals("5 min"), "Waits read plainly");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "discord")
    public static void channelRenamesSpeakDiscordsApiAndHonourItsLimits(GameTestHelper h) {
        Queue<String> seen = new ConcurrentLinkedQueue<>();
        Queue<int[]> answers = new ConcurrentLinkedQueue<>(List.of(new int[]{200}, new int[]{429}, new int[]{403}, new int[]{404}, new int[]{400}));
        HttpServer api = discord(seen, () -> {
            int[] next = answers.poll();
            return next == null ? 500 : next[0];
        });
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        try {
            String base = "http://127.0.0.1:" + api.getAddress().getPort() + "/api/v10";
            long now = 1_000_000;
            var done = DiscordLink.rename(http, base, "secret-token", CHANNEL, "🟢 Online: 3/20", now);
            h.assertTrue(done.done() && done.problem() == null, "A 200 is a rename: " + done);
            h.assertTrue(done.retryAt() == now + DiscordLink.RENAME_GAP, "The next rename waits five minutes, inside Discord's two per ten");
            h.assertTrue(seen.poll().equals("PATCH /api/v10/channels/" + CHANNEL + " | Bot secret-token | {\"name\":\"🟢 Online: 3/20\"}"),
                    "It PATCHes the channel's name as the bot, emoji intact");

            var limited = DiscordLink.rename(http, base, "secret-token", CHANNEL, "x", now);
            h.assertTrue(!limited.done() && limited.problem() == null && limited.retryAt() == now + 13_500,
                    "A 429 waits Discord's retry_after (12.5 s) and a second more: " + limited);
            var forbidden = DiscordLink.rename(http, base, "secret-token", CHANNEL, "x", now);
            h.assertTrue(forbidden.problem() != null && forbidden.problem().contains("Manage Channels"), "A 403 says which permission is missing");
            var missing = DiscordLink.rename(http, base, "secret-token", CHANNEL, "x", now);
            h.assertTrue(missing.problem() != null && missing.problem().contains("no channel"), "A 404 says the channel can't be found");
            var refused = DiscordLink.rename(http, base, "secret-token", CHANNEL, "bad", now);
            h.assertTrue(refused.problem() != null && refused.problem().contains("Name is invalid"), "A 400 passes on Discord's reason: " + refused);
            var broken = DiscordLink.rename(http, base, "secret-token", CHANNEL, "x", now);
            h.assertTrue(!broken.done() && broken.problem() == null && broken.retryAt() == now + 60_000,
                    "Anything else is tried again in a minute");

            api.stop(0);
            var away = DiscordLink.rename(http, base, "secret-token", CHANNEL, "x", now);
            h.assertTrue(!away.done() && away.problem() == null && away.retryAt() == now + 60_000 && away.note().contains("couldn't reach"),
                    "An unreachable Discord is tried again in a minute: " + away);
        } finally {
            api.stop(0);
            http.shutdownNow();
        }
        h.succeed();
    }

    /**
     * The real worker thread, with the bot's status off so it never dials Discord: the first count renames the channel,
     * a change within five minutes waits, and stopping names the channel offline.
     */
    @GameTest(template = "rewind_empty", batch = "discord")
    public static void workerPacesRenamesAndNamesTheChannelOfflineOnStop(GameTestHelper h) {
        Queue<String> seen = new ConcurrentLinkedQueue<>();
        HttpServer api = discord(seen, () -> 200);
        String was = DiscordLink.api;
        DiscordLink.api = "http://127.0.0.1:" + api.getAddress().getPort() + "/api/v10";
        var settings = values("secret-token", false, CHANNEL);
        var worker = new DiscordLink.Worker();
        var one = new DiscordLink.Snapshot(settings, true, 1, 20, List.of("Ana"));
        var two = new DiscordLink.Snapshot(settings, true, 2, 20, List.of("Ana", "Bo"));
        try {
            worker.post(one);
            await(() -> worker.channelLine(one).contains("named \"Online 1/20\""));
            h.assertTrue(names(seen).equals(List.of("Online 1/20")), "The first count renames the channel at once: " + seen);
            h.assertTrue(worker.channelLine(one).contains("named \"Online 1/20\""), "The console shows the name: " + worker.channelLine(one));
            h.assertTrue(worker.statusLine(one).contains("off"), "With showStatus off the bot never logs in");
            worker.post(two);
            var looked = new java.util.concurrent.CountDownLatch(1);
            worker.run(looked::countDown); // Behind the second count in the worker's line, so it has been dealt with by then.
            await(() -> looked.getCount() == 0);
            h.assertTrue(looked.getCount() == 0, "The worker takes the second count");
            h.assertTrue(names(seen).equals(List.of("Online 1/20")), "A second rename waits out Discord's limit: " + seen);
            String line = worker.channelLine(two);
            h.assertTrue(line.contains("becomes \"Online 2/20\" in 5 min"), "The console says when it changes: " + line);
            worker.stop(two);
            h.assertTrue(names(seen).equals(List.of("Online 1/20", "Offline")), "Stopping names the channel offline: " + seen);
        } finally {
            worker.stop(null); // Stopping twice is a no-op.
            api.stop(0);
            DiscordLink.api = was;
        }
        h.succeed();
    }

    /**
     * Holds the test until the worker's own thread has got there, for up to ten real seconds. Game ticks can't time it: a
     * test server runs them as fast as it can, so 40 of them could pass before the thread had made its first request.
     */
    private static void await(java.util.function.BooleanSupplier done) {
        long until = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        while (!done.getAsBoolean() && System.nanoTime() < until) {
            try {
                Thread.sleep(5);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    @GameTest(template = "rewind_empty", batch = "discord")
    public static void consoleRowAndCommandsShowTheLink(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var row = AdminEvents.describe(server, null).stream().filter(e -> e.id().equals(AdminEvents.DISCORD)).findFirst().orElse(null);
        h.assertTrue(row != null, "The console has a Discord link row");
        h.assertTrue(AdminEvents.tool(AdminEvents.DISCORD) && !AdminEvents.setting(AdminEvents.DISCORD),
                "It is a tool row, so Cancel all events leaves it alone");
        h.assertTrue(AdminEvents.toolState(AdminEvents.DISCORD, true).equals("CONNECTED")
                && AdminEvents.toolState(AdminEvents.TOWNS, true).equals("FOUND"), "Its state reads as a connection");
        if (!DiscordLink.enabled()) {
            h.assertFalse(row.canStart(), "With no token its buttons are off");
            h.assertTrue(row.status().contains("no bot token") && row.status().contains(DiscordSettings.FILE),
                    "and it says where the token goes: " + row.status());
            h.assertTrue(AdminEvents.start(server, null, AdminEvents.DISCORD, 0).contains("cannot start"), "A forged press does nothing");
        }
        h.assertTrue(row.starts().equals(List.of("Update now", "Reconnect")), "Its buttons");
        // The Commands tab (admin/AdminCommands) lists what the live tree gives an operator, so these show up there.
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "discord-admin"));
        var dispatcher = server.getCommands().getDispatcher();
        var root = dispatcher.getRoot().getChild("heroesevolved");
        var usages = List.of(dispatcher.getAllUsage(root, p.createCommandSourceStack().withPermission(2), true));
        for (String c : new String[]{"discord", "discord update", "discord reconnect"})
            h.assertTrue(usages.contains(c), "Operators can run /heroesevolved " + c);
        h.assertTrue(dispatcher.getAllUsage(root, p.createCommandSourceStack().withPermission(0), true).length == 0,
                "Players who aren't operators can't");
        h.succeed();
    }

    private static DiscordSettings.Values values(String token, boolean showStatus, String channel) {
        return new DiscordSettings.Values(token, showStatus, DiscordSettings.Activity.CUSTOM, "{online}/{max} players online",
                true, channel, "Online {online}/{max}", "Offline");
    }

    private static JsonObject json(String text) { return JsonParser.parseString(text).getAsJsonObject(); }

    private static List<String> names(Queue<String> seen) {
        return seen.stream().map(s -> json(s.substring(s.lastIndexOf(" | ") + 3)).get("name").getAsString()).toList();
    }

    /** A stand-in for Discord's REST API on a free local port: records each request, answers with {@code status}. */
    private static HttpServer discord(Queue<String> seen, java.util.function.IntSupplier status) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " | "
                        + exchange.getRequestHeaders().getFirst("Authorization") + " | " + body);
                int code = status.getAsInt();
                String answer = switch (code) {
                    case 429 -> "{\"message\":\"You are being rate limited.\",\"retry_after\":12.5,\"global\":false}";
                    // Discord's own shape: the field's reason sits deep inside "errors".
                    case 400 -> "{\"message\":\"Invalid Form Body\",\"code\":50035,\"errors\":{\"name\":{\"_errors\":"
                            + "[{\"code\":\"BASE_TYPE_BAD_LENGTH\",\"message\":\"Name is invalid\"}]}}}";
                    default -> "{}";
                };
                byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(code, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }
}
