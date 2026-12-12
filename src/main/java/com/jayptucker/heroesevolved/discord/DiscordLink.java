package com.jayptucker.heroesevolved.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * Shows how many players are online in Discord, through a bot the server's owner makes ({@code docs/discord.md}): as
 * the bot's status ("3/20 players online", green while anyone plays, idle while nobody does, offline once the server
 * stops) and, if asked, as a voice channel's name. It runs inside the server, so it works the same on a dedicated
 * server and in a world hosted from someone's game (once that world is open to LAN), with nothing else to run.
 * <p>
 * Settings are in {@link DiscordSettings}; empty token, nothing happens (no thread, no connection). The server thread
 * only counts players once a second and hands the count over; every call to Discord happens on one worker thread
 * ({@link Worker}), so a slow or unreachable Discord never holds up a tick. Operators see it in the admin console's
 * "Discord link" row ({@code AdminEvents.DISCORD}) and {@code /heroesevolved discord}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DiscordLink {
    /** Discord renames a channel at most twice every ten minutes, so the link renames at most once every five. */
    static final long RENAME_GAP = 5 * 60_000;
    /** How long to wait before connecting again after a failure: doubling from the first to the last. */
    static final long FIRST_BACKOFF = 5_000, LAST_BACKOFF = 5 * 60_000;
    /** Discord's REST API. Game tests point it at a local server. */
    static String api = "https://discord.com/api/v10";

    private static volatile Worker worker;
    /** The last count handed to the worker (server thread). */
    private static Snapshot posted;

    private DiscordLink() {}

    /** What the link should be showing: the settings and the players, as one value the worker can compare. */
    record Snapshot(DiscordSettings.Values settings, boolean reporting, int online, int max, List<String> names) {
        String statusText() {
            return DiscordSettings.fill(settings.statusText(), online, max, names, DiscordSettings.STATUS_LIMIT);
        }

        String channelName() {
            return DiscordSettings.fill(settings.channelText(), online, max, names, DiscordSettings.CHANNEL_LIMIT);
        }

        JsonObject presence() {
            return DiscordGateway.presence(settings.activity(), statusText(), settings.idleWhenEmpty() && online == 0);
        }
    }

    /**
     * Whether this server should show up in Discord: a dedicated server always; a world in someone's own game only once
     * it is open to LAN (Essential's Host World too), so a single-player world never reports itself.
     */
    static boolean reporting(boolean dedicated, boolean published) { return dedicated || published; }

    static Snapshot snapshot(MinecraftServer server, DiscordSettings.Values settings) {
        var list = server.getPlayerList();
        List<String> names = list.getPlayers().stream().map(p -> p.getGameProfile().getName()).toList();
        return new Snapshot(settings, reporting(server.isDedicatedServer(), server.isPublished()), list.getPlayerCount(),
                server.getMaxPlayers(), names);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        DiscordSettings.Values settings = DiscordSettings.read();
        if (!settings.on() && worker == null) return;
        Snapshot now = snapshot(server, settings);
        if (now.equals(posted)) return;
        posted = now;
        Worker w = worker;
        if (w == null) worker = w = new Worker();
        w.post(now);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        Worker w = worker;
        worker = null;
        Snapshot last = posted;
        posted = null;
        if (w != null) w.stop(last);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // What operators see and press

    /** Whether the bot is logged in to Discord right now. */
    public static boolean connected() {
        Worker w = worker;
        return w != null && w.connected;
    }

    /** Whether a token is set, so the console's buttons have something to act on. */
    public static boolean enabled() { return DiscordSettings.read().on(); }

    /** A few sentences on what the link is doing, for the console and {@code /heroesevolved discord}. */
    public static String status() {
        Snapshot s = posted;
        DiscordSettings.Values v = s != null ? s.settings() : DiscordSettings.read();
        if (!v.on()) return "Off: no bot token. Put your bot's token in config/" + DiscordSettings.FILE
                + " (docs/discord.md shows how to make the bot); the file is read again when you save it.";
        Worker w = worker;
        if (w == null || s == null) return "Starting: the first count goes out within a second.";
        if (!s.reporting()) return "Waiting: this world runs in your own game and isn't open to LAN, so the bot doesn't report it."
                + " Open it to LAN (or host it with Essential) and the bot shows its players.";
        return w.statusLine(s) + " " + w.channelLine(s);
    }

    /** Send the count again now: the status at once, the channel as soon as Discord allows. */
    public static String update() {
        Worker w = worker;
        if (w == null || !enabled()) return status();
        w.run(w::refresh);
        long wait = w.nextRename - System.currentTimeMillis();
        Snapshot s = posted;
        return "Sending the count again. " + (s == null || !s.settings().channel() ? ""
                : wait > 0 ? "Discord lets the channel be renamed again in " + time(wait) + "; it changes then."
                : "The channel is renamed now.");
    }

    /** Drop the connection and connect again, forgetting any refusal (after fixing the token or the bot's permissions). */
    public static String reconnect() {
        Worker w = worker;
        if (w == null || !enabled()) return status();
        w.run(w::restart);
        return "Connecting to Discord again; the console shows how it went in a moment.";
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("heroesevolved").requires(source -> source.hasPermission(2))
                .then(Commands.literal("discord")
                        .executes(c -> reply(c.getSource(), status()))
                        .then(Commands.literal("update").executes(c -> reply(c.getSource(), update())))
                        .then(Commands.literal("reconnect").executes(c -> reply(c.getSource(), reconnect())))));
    }

    private static int reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    static String time(long millis) {
        long seconds = Math.max(1, (millis + 999) / 1000);
        return seconds < 90 ? seconds + " s" : (seconds + 30) / 60 + " min";
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Renaming the channel (REST)

    /** One rename's outcome: done, try again at {@code retryAt}, or a {@code problem} that stops renaming until fixed. */
    record Renamed(boolean done, long retryAt, String problem, String note) {}

    /** Renames channel {@code channelId} to {@code name}, waiting at most a few seconds. Never throws. */
    static Renamed rename(HttpClient http, String api, String token, String channelId, String name, long now) {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        HttpResponse<String> response;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(api + "/channels/" + channelId))
                    .timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bot " + token)
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "DiscordBot (heroesevolved, 1)")
                    .method("PATCH", HttpRequest.BodyPublishers.ofString(body.toString()))
                    .build();
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return new Renamed(false, now + 60_000, null, "interrupted");
        } catch (Exception error) {
            return new Renamed(false, now + 60_000, null, "couldn't reach Discord (" + reason(error) + "); trying again in a minute");
        }
        int code = response.statusCode();
        if (code / 100 == 2) return new Renamed(true, now + RENAME_GAP, null, null);
        return switch (code) {
            case 429 -> {
                double after = 60;
                try {
                    after = JsonParser.parseString(response.body()).getAsJsonObject().get("retry_after").getAsDouble();
                } catch (RuntimeException ignored) {
                    var header = response.headers().firstValue("Retry-After");
                    if (header.isPresent()) try { after = Double.parseDouble(header.get()); } catch (NumberFormatException ignoredToo) {}
                }
                long wait = Math.max(5_000, (long) Math.ceil(after * 1000) + 1_000);
                yield new Renamed(false, now + wait, null, "Discord asked to wait " + time(wait) + " before the next rename");
            }
            case 401 -> new Renamed(false, 0, "Discord refused the bot token (401). Copy it again from the Developer Portal.", null);
            case 403 -> new Renamed(false, 0, "The bot may not rename channel " + channelId
                    + ": give its role Manage Channels (and View Channel) on that channel, then press Reconnect.", null);
            case 404 -> new Renamed(false, 0, "Discord has no channel " + channelId + " that the bot can see: check channelId,"
                    + " and that the bot was invited to that server.", null);
            case 400 -> new Renamed(false, 0, "Discord refused the name \"" + name + "\" (" + message(response.body()) + ").", null);
            default -> new Renamed(false, now + 60_000, null, "Discord answered " + code + "; trying again in a minute");
        };
    }

    /** Discord's reason for a refusal: a field's own reason if it gives one ("errors" → … → "_errors"), else its message. */
    private static String message(String body) {
        try {
            JsonObject o = JsonParser.parseString(body).getAsJsonObject();
            String field = fieldError(o.get("errors"));
            if (field != null) return field;
            return o.has("message") ? o.get("message").getAsString() : body;
        } catch (RuntimeException error) {
            return body.length() > 120 ? body.substring(0, 120) : body;
        }
    }

    private static String fieldError(com.google.gson.JsonElement e) {
        if (e == null || !e.isJsonObject()) return null;
        JsonObject o = e.getAsJsonObject();
        if (o.has("_errors") && o.get("_errors").isJsonArray() && !o.getAsJsonArray("_errors").isEmpty()) {
            var first = o.getAsJsonArray("_errors").get(0);
            if (first.isJsonObject() && first.getAsJsonObject().has("message")) return first.getAsJsonObject().get("message").getAsString();
        }
        for (var entry : o.entrySet()) {
            String found = fieldError(entry.getValue());
            if (found != null) return found;
        }
        return null;
    }

    static String reason(Throwable error) {
        Throwable e = error;
        while ((e instanceof CompletionException || e instanceof java.util.concurrent.ExecutionException) && e.getCause() != null)
            e = e.getCause();
        String message = e.getMessage();
        return e.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The worker: one thread that owns the connection and every call to Discord

    static final class Worker {
        private final ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Heroes Evolved Discord link");
            t.setDaemon(true);
            return t;
        });
        private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

        /** The latest count from the server thread. */
        private volatile Snapshot wanted;

        // Read by the server thread for the status line.
        volatile boolean connected;
        volatile String bot, shownStatus, shownChannel, problem, channelProblem, channelNote, lastError;
        volatile long renamedAt = -1, nextRename, nextConnect;

        // The worker thread's own.
        private String token = "", channelFor = "", sentPresence;
        private WebSocket socket;
        private DiscordGateway gateway;
        private boolean connecting;
        private int generation;
        private ScheduledFuture<?> heartbeat;
        private CompletableFuture<?> sending = CompletableFuture.completedFuture(null);
        private long backoff = FIRST_BACKOFF;

        Worker() {
            exec.scheduleWithFixedDelay(this::pump, 2, 2, TimeUnit.SECONDS);
        }

        void post(Snapshot s) {
            wanted = s;
            run(this::pump);
        }

        /** Runs {@code task} on the worker; false if it has stopped. */
        boolean run(Runnable task) {
            try {
                exec.execute(() -> {
                    try {
                        task.run();
                    } catch (RuntimeException error) {
                        HeroesEvolved.LOGGER.warn("Discord link: {}", reason(error));
                    }
                });
                return true;
            } catch (RejectedExecutionException stopped) {
                return false; // The server is stopping; nothing more to say to Discord.
            }
        }

        /** Brings Discord in line with {@link #wanted}: connects, sends a changed status, renames the channel when allowed. */
        private void pump() {
            Snapshot s = wanted;
            if (s == null) return;
            long now = System.currentTimeMillis();
            DiscordSettings.Values v = s.settings();
            if (!v.token().equals(token)) { // A new token, or none: start over.
                drop();
                token = v.token();
                problem = null;
                channelProblem = null;
                shownChannel = null;
                backoff = FIRST_BACKOFF;
                nextConnect = now;
            }
            if (!v.on() || !s.reporting()) {
                drop();
                return;
            }
            if (!v.showStatus()) drop();
            else if (socket == null && !connecting && problem == null && now >= nextConnect) connect(s);
            if (gateway != null && gateway.ready) {
                JsonObject presence = s.presence();
                if (!presence.toString().equals(sentPresence)) {
                    send(DiscordGateway.update(presence));
                    sentPresence = presence.toString();
                    shownStatus = s.statusText();
                }
            }
            channel(s, now);
        }

        private void channel(Snapshot s, long now) {
            DiscordSettings.Values v = s.settings();
            if (!v.channel()) return;
            if (!v.channelId().equals(channelFor)) { // Another channel: what we knew about the old one no longer holds.
                channelFor = v.channelId();
                channelProblem = null;
                shownChannel = null;
                nextRename = 0;
            }
            if (channelProblem != null) return;
            String bad = v.channelProblem();
            if (bad != null) {
                channelProblem = bad;
                return;
            }
            String name = s.channelName();
            if (name.equals(shownChannel) || now < nextRename) return;
            Renamed r = rename(http, api, token, v.channelId(), name, now);
            if (r.done()) {
                shownChannel = name;
                renamedAt = now;
            }
            if (r.problem() != null) {
                channelProblem = r.problem();
                HeroesEvolved.LOGGER.warn("Discord link: {}", r.problem());
            }
            nextRename = r.retryAt();
            channelNote = r.note();
        }

        private void connect(Snapshot s) {
            int gen = ++generation;
            connecting = true;
            DiscordGateway g = new DiscordGateway(token, s.presence());
            String presence = s.presence().toString();
            String text = s.statusText();
            http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(15))
                    .buildAsync(URI.create(DiscordGateway.URL), new Listener(gen, g, presence, text))
                    .whenComplete((ws, error) -> {
                        if (error != null) run(() -> {
                            if (gen != generation) return;
                            connecting = false;
                            retry("couldn't reach Discord (" + reason(error) + ")");
                        });
                    });
        }

        private void opened(int gen, WebSocket ws, DiscordGateway g, String presence, String text) {
            if (gen != generation) {
                ws.abort();
                return;
            }
            connecting = false;
            socket = ws;
            gateway = g;
            sentPresence = presence; // The login carries this status.
            shownStatus = text;
        }

        private void received(int gen, String message) {
            if (gen != generation || gateway == null) return;
            boolean wasReady = gateway.ready;
            for (String reply : gateway.receive(message)) send(reply);
            if (gateway.heartbeatMillis > 0 && heartbeat == null) {
                long every = gateway.heartbeatMillis;
                heartbeat = exec.scheduleAtFixedRate(() -> beat(gen), (long) (every * ThreadLocalRandom.current().nextDouble()),
                        every, TimeUnit.MILLISECONDS);
            }
            if (gateway.ready && !wasReady) {
                connected = true;
                bot = gateway.user;
                backoff = FIRST_BACKOFF;
                lastError = null;
                HeroesEvolved.LOGGER.info("Discord link: connected as {}.", bot);
                pump();
            }
            if (gateway != null && gateway.reconnect) {
                drop();
                nextConnect = System.currentTimeMillis() + ThreadLocalRandom.current().nextLong(1_000, 5_000);
            }
        }

        private void beat(int gen) {
            if (gen != generation || gateway == null) return;
            String beat = gateway.heartbeat();
            if (beat != null) {
                send(beat);
                return;
            }
            drop();
            retry("Discord stopped answering");
        }

        private void closed(int gen, int code, String reason) {
            if (gen != generation) return;
            connecting = false;
            drop();
            String refused = DiscordGateway.refusal(code);
            if (refused != null) {
                problem = refused;
                HeroesEvolved.LOGGER.warn("Discord link: {}", refused);
                return;
            }
            retry(code < 0 ? reason : "Discord closed the connection (" + code + (reason == null || reason.isBlank() ? "" : ", " + reason) + ")");
        }

        private void retry(String why) {
            if (!why.equals(lastError)) HeroesEvolved.LOGGER.info("Discord link: {}; trying again in {}.", why, time(backoff));
            lastError = why;
            nextConnect = System.currentTimeMillis() + backoff;
            backoff = Math.min(backoff * 2, LAST_BACKOFF);
        }

        private void send(String text) {
            WebSocket ws = socket;
            if (ws == null) return;
            // A WebSocket takes one message at a time: queue each behind the last.
            sending = sending.handle((r, e) -> null).thenCompose(ignored -> ws.sendText(text, true));
        }

        /**
         * Closes the connection, if any, so Discord shows the bot offline at once; callbacks from it are ignored from
         * now on. Returns when the goodbye has gone out.
         */
        private CompletableFuture<?> drop() {
            generation++;
            connecting = false;
            if (heartbeat != null) heartbeat.cancel(false);
            heartbeat = null;
            WebSocket ws = socket;
            socket = null;
            gateway = null;
            connected = false;
            sentPresence = null;
            CompletableFuture<?> queued = sending;
            sending = CompletableFuture.completedFuture(null);
            if (ws == null) return CompletableFuture.completedFuture(null);
            return queued.handle((r, e) -> null).thenCompose(ignored -> ws.sendClose(WebSocket.NORMAL_CLOSURE, ""))
                    .orTimeout(3, TimeUnit.SECONDS)
                    .whenComplete((r, e) -> ws.abort());
        }

        private void refresh() {
            sentPresence = null;
            shownChannel = null;
            pump();
        }

        private void restart() {
            drop();
            problem = null;
            channelProblem = null;
            lastError = null;
            backoff = FIRST_BACKOFF;
            nextConnect = 0;
            shownChannel = null;
            pump();
        }

        /** Called on the server thread as it stops: name the channel offline, log out, and end the thread. */
        void stop(Snapshot last) {
            var done = new CompletableFuture<Void>();
            boolean running = run(() -> {
                try {
                    if (last != null && last.reporting() && last.settings().channel() && channelProblem == null
                            && last.settings().channelProblem() == null && !last.settings().offlineText().isBlank()) {
                        String name = DiscordSettings.fill(last.settings().offlineText(), 0, last.max(), List.of(),
                                DiscordSettings.CHANNEL_LIMIT);
                        rename(http, api, token, last.settings().channelId(), name, System.currentTimeMillis());
                    }
                    drop().get(3, TimeUnit.SECONDS);
                } catch (Exception ignored) {
                    // The goodbye didn't go out in time; Discord notices the missing heartbeat within a minute.
                } finally {
                    done.complete(null);
                }
            });
            if (!running) return; // Stopped already.
            try {
                done.get(6, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // Discord was slow; the server stops anyway.
            }
            exec.shutdown();
            try {
                exec.awaitTermination(1, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            http.shutdownNow();
        }

        String statusLine(Snapshot s) {
            if (!s.settings().showStatus()) return "Bot status: off (showStatus is false).";
            if (problem != null) return "Refused: " + problem + " Then press Reconnect.";
            if (connected) return "Connected as " + bot + "; its status reads \"" + shownStatus + "\" ("
                    + (s.settings().idleWhenEmpty() && s.online() == 0 ? "idle while nobody is on" : "online") + ").";
            long wait = nextConnect - System.currentTimeMillis();
            if (lastError != null && wait > 0) return "Not connected: " + lastError + ". Trying again in " + time(wait) + ".";
            return "Connecting to Discord...";
        }

        String channelLine(Snapshot s) {
            DiscordSettings.Values v = s.settings();
            if (!v.channel()) return "No channel to rename (channelId is empty).";
            if (channelProblem != null) return "Channel: " + channelProblem;
            long now = System.currentTimeMillis();
            String line = shownChannel == null ? "Channel " + v.channelId() + ": not renamed yet."
                    : "Channel " + v.channelId() + ": named \"" + shownChannel + "\" " + time(now - renamedAt) + " ago.";
            if (channelNote != null) line += " Last try: " + channelNote + ".";
            String want = s.channelName();
            if (!want.equals(shownChannel) && nextRename > now)
                line += " It becomes \"" + want + "\" in " + time(nextRename - now) + " (Discord allows two renames every ten minutes).";
            return line;
        }

        private final class Listener implements WebSocket.Listener {
            private final int gen;
            private final DiscordGateway gateway;
            private final String presence, text;
            private final StringBuilder parts = new StringBuilder();

            Listener(int gen, DiscordGateway gateway, String presence, String text) {
                this.gen = gen;
                this.gateway = gateway;
                this.presence = presence;
                this.text = text;
            }

            @Override
            public void onOpen(WebSocket ws) {
                run(() -> opened(gen, ws, gateway, presence, text));
                ws.request(1);
            }

            @Override
            public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                parts.append(data);
                if (last) {
                    String message = parts.toString();
                    parts.setLength(0);
                    run(() -> received(gen, message));
                }
                ws.request(1);
                return null;
            }

            @Override
            public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
                run(() -> closed(gen, code, reason));
                return null;
            }

            @Override
            public void onError(WebSocket ws, Throwable error) {
                run(() -> closed(gen, -1, "lost the connection (" + reason(error) + ")"));
            }
        }
    }
}
