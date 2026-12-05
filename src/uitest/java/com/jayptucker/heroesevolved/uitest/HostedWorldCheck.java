package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.DiveBombService;
import com.jayptucker.heroesevolved.flight.FlightDynamicsService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.render.FlightPoseRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The hosted-world check ({@code tools/hosted-world-check.init.gradle}, flag {@code heroes.preview.hosted}, role in
 * {@code heroes.check.role}): two real clients, one hosting its world for the other over the network as Open to LAN and
 * Essential's Host World do. The host's integrated server runs the scenes and tells the guest's client what to look at
 * and when to photograph with system chat lines that start with {@link #PREFIX} (the guest hides them). Before every
 * photograph the watching client checks what it is about to draw: the other player in the flight pose, or showing a
 * gesture.
 * <p>
 * The world is opened the way Essential's Host World opens it (survival, no game mode forced on anyone, commands off
 * for guests). Besides flights started by the server, each player also flies the way a player does, with the keys:
 * jump twice to take off, a scroll notch for speed, forward held. Then both clients reload their resources (as a
 * server's resource pack makes a guest do) and one more flight is checked.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class HostedWorldCheck {
    static final String PREFIX = "[hosted-check] ", HOST = "HostHero", GUEST = "GuestHero";
    private static final int GUEST_WAIT = 20 * 60 * 4, JOIN_ATTEMPTS = 30;
    /** How far round a circle the flyer turns each tick, and the circle's radius at the slowest cruise. */
    private static final float CIRCLE = 6;
    private static final double RADIUS = 13;
    /** Where the scenes play: well clear of the stasis bunker a new world builds at its origin. */
    private static final int AT = 200;
    private static int ticks, worldTicks, joinedAt = -1, nextTry = 200, attempts, gone;
    private static boolean started, published, ended, joined;
    private static volatile boolean guestHere;
    private static String look, capture;
    private static float circle;
    /** Who is being sampled every tick while they fly, and what was seen: ticks, ticks drawn in the flight pose, steps. */
    private static String sampled;
    private static int samples, posed;
    private static final java.util.List<net.minecraft.world.phys.Vec3> TRAIL = new java.util.ArrayList<>();
    /** Ticks since this client began flying by its keys, or -1 when its keys are its own. */
    private static int pilot = -1;
    /** When the host tells the guest the check is over, by ticks since the scenes began. */
    private static final int DONE = 640;

    private HostedWorldCheck() {
    }

    private static boolean on() {
        return Boolean.getBoolean("heroes.preview.hosted");
    }

    private static boolean host() {
        return "host".equals(System.getProperty("heroes.check.role", "host"));
    }

    private static int port() {
        return Integer.getInteger("heroes.check.port", 25598);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!on() || ended) return;
        Minecraft mc = Minecraft.getInstance();
        ticks++;
        if (mc.getOverlay() != null) return;
        if (host()) hostTick(mc);
        else guestTick(mc);
        if (mc.player == null) return;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (circle != 0) {
            mc.player.setYRot(mc.player.getYRot() + circle);
            mc.player.yRotO = mc.player.getYRot();
        }
        if (look != null) lookAt(mc, look);
        if (sampled != null) sample(mc);
        if (pilot >= 0) pilot(mc);
    }

    // ------------------------------------------------------------------
    // The host: its world, the scenes, its own photographs
    // ------------------------------------------------------------------

    private static void hostTick(Minecraft mc) {
        if (!started && ticks > 40 && mc.screen != null) {
            started = true;
            mc.options.onboardAccessibility = false;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Hosted-" + System.currentTimeMillis(),
                    new LevelSettings("Hosted world check", GameType.SURVIVAL, false, Difficulty.EASY, true, rules,
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),
                    mc.screen);
        }
        IntegratedServer server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) return;
        worldTicks++;
        if (worldTicks == 40) {
            mc.options.hideGui = true;
            mc.options.fov().set(30);
            // A guest signs in as the host's server asks; a development client has no account to sign in with, so the
            // world is opened without online sign-in, as Essential's own relay effectively does for its guests.
            server.setUsesAuthentication(false);
            // As Essential's Host World opens a world: no game mode forced on anyone, and commands off for guests.
            published = server.publishServer(null, false, port());
            PreviewQuiet.check("HOSTED_CHECK", published, "the host opened its world on port " + port());
            if (!published) { end(); return; }
        }
        if (!published) return;
        if (joinedAt < 0) {
            server.execute(() -> guestHere = server.getPlayerList().getPlayerByName(GUEST) != null);
            if (guestHere) {
                joinedAt = worldTicks;
                PreviewQuiet.report("HOSTED_CHECK the guest joined the hosted world");
            } else if (worldTicks > GUEST_WAIT) {
                PreviewQuiet.report("HOSTED_CHECK FAIL no guest joined in four minutes");
                end();
            }
            return;
        }
        if (worldTicks % 20 == 0) server.execute(() -> guestHere = server.getPlayerList().getPlayerByName(GUEST) != null);
        int t = worldTicks - joinedAt - 100;
        if (t >= 0 && t < DONE && !guestHere) {
            PreviewQuiet.report("HOSTED_CHECK FAIL the guest left the hosted world during the check");
            end();
            return;
        }
        scene(mc, server, t);
    }

    /** The scenes, by ticks since they began: each player flies round the other, then each gestures at the other. */
    private static void scene(Minecraft mc, IntegratedServer server, int t) {
        switch (t) {
            case 0 -> both(server, (h, g) -> {
                h.serverLevel().setDayTime(6000);
                for (ServerPlayer p : new ServerPlayer[]{h, g}) {
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                            .assignDormant(ModAbilities.FLIGHT_ID).unlock(ModAbilities.FLIGHT_ID));
                    PlayerProgressionService.setLevel(p, 5);
                    PlayerPowerSyncService.sync(p);
                }
                fly(h, g);
                tell(g, "fov 30", "hud off", "camera first", "look " + HOST);
            });
            case 2 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                circle = CIRCLE;
            }
            case 20 -> {
                startSampling(HOST);
                tell(server, "sample " + HOST);
            }
            case 65 -> {
                stopSampling();
                tell(server, "sample -");
            }
            case 40 -> {
                tell(server, "shoot guest-sees-host-flying-1.png fly " + HOST);
                shoot("host-flying-self.png", "fly " + HOST);
            }
            case 55 -> tell(server, "shoot guest-sees-host-flying-2.png fly " + HOST);
            case 70 -> {
                circle = 0;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                both(server, (h, g) -> land(h));
            }
            case 100 -> {
                look = GUEST;
                both(server, (h, g) -> {
                    // Told before the teleport, so a slow connection can't bring the teleport first and leave the guest
                    // looking down at the host for a tick (it then dives into the ground).
                    tell(g, "look -", "camera back", "circle " + CIRCLE);
                    fly(g, h);
                });
            }
            case 140 -> {
                shoot("host-sees-guest-flying-1.png", "fly " + GUEST);
                tell(server, "shoot guest-flying-self.png fly " + GUEST);
            }
            case 120 -> {
                startSampling(GUEST);
                tell(server, "sample " + GUEST);
            }
            case 155 -> shoot("host-sees-guest-flying-2.png", "fly " + GUEST);
            case 165 -> {
                stopSampling();
                tell(server, "sample -");
            }
            case 170 -> both(server, (h, g) -> {
                land(g);
                tell(g, "circle 0", "camera first");
            });
            case 200 -> both(server, (h, g) -> {
                stand(h, 0, 0, 0);
                stand(g, 0, 4, 180);
                tell(g, "look " + HOST);
            });
            case 215 -> both(server, (h, g) -> ArmPosePayload.show(h, ArmPose.EARTH_STOMP, 40));
            case 219 -> tell(server, "shoot guest-sees-host-gesture.png pose " + HOST + " " + ArmPose.EARTH_STOMP);
            case 240 -> both(server, (h, g) -> ArmPosePayload.show(g, ArmPose.EARTH_STOMP, 40));
            case 244 -> shoot("host-sees-guest-gesture.png", "pose " + GUEST + " " + ArmPose.EARTH_STOMP);
            // The host flies by its keys round the guest, as a player does.
            case 260 -> {
                look = null;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                both(server, (h, g) -> {
                    clear(h);
                    clear(g);
                    stand(h, RADIUS, 0, 0);
                    stand(g, 0, 0, 0);
                    PlayerEnergyService.restore(h, 999);
                    tell(g, "camera first", "look " + HOST);
                });
            }
            case 270 -> pilot = 0;
            case 302 -> circle = CIRCLE;
            case 310 -> {
                startSampling(HOST);
                tell(server, "sample " + HOST);
            }
            case 330 -> {
                tell(server, "shoot guest-sees-host-by-keys.png fly " + HOST);
                shoot("host-by-keys-self.png", "fly " + HOST);
            }
            case 336 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 340 -> shoot("host-by-keys-first-person.png", "fly " + HOST);
            case 344 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 355 -> {
                stopSampling();
                tell(server, "sample -");
            }
            case 360 -> {
                stopPilot(mc);
                circle = 0;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                both(server, (h, g) -> land(h));
            }
            // Then the guest flies by its keys round the host.
            case 380 -> {
                look = GUEST;
                both(server, (h, g) -> {
                    clear(h);
                    clear(g);
                    stand(h, 0, 0, 0);
                    stand(g, RADIUS, 0, 0);
                    PlayerEnergyService.restore(g, 999);
                    tell(g, "look -", "camera back", "keys");
                });
            }
            case 412 -> tell(server, "circle " + CIRCLE);
            case 425 -> {
                startSampling(GUEST);
                tell(server, "sample " + GUEST);
            }
            case 445 -> {
                shoot("host-sees-guest-by-keys.png", "fly " + GUEST);
                tell(server, "shoot guest-by-keys-self.png fly " + GUEST);
            }
            case 470 -> {
                stopSampling();
                tell(server, "sample -");
            }
            case 475 -> both(server, (h, g) -> {
                tell(g, "keys -", "circle 0", "camera first");
                land(g);
            });
            // Both reload their resources, as a server's resource pack makes a guest do, and the host flies once more.
            case 495 -> {
                // Level, and no longer turned to the guest on the ground, or the next flight steers into the grass.
                look = null;
                mc.player.setXRot(0);
                tell(server, "reload");
                mc.reloadResourcePacks();
            }
            case 560 -> both(server, (h, g) -> {
                fly(h, g);
                tell(g, "look " + HOST);
            });
            case 562 -> {
                look = null;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                circle = CIRCLE;
            }
            case 580 -> {
                startSampling(HOST);
                tell(server, "sample " + HOST);
            }
            case 600 -> {
                tell(server, "shoot guest-sees-host-after-reload.png fly " + HOST);
                shoot("host-after-reload-self.png", "fly " + HOST);
            }
            case 625 -> {
                stopSampling();
                tell(server, "sample -");
            }
            case 630 -> {
                circle = 0;
                both(server, (h, g) -> land(h));
            }
            case DONE -> tell(server, "done");
            case DONE + 60 -> {
                PreviewQuiet.report("HOSTED_CHECK the host ran every scene");
                end();
            }
            default -> { }
        }
    }

    /**
     * Flies this client by its own keys, as a player does: jump pressed twice inside Flight's double-tap window, then
     * (once the takeoff is over) one scroll notch for the first cruise speed, then forward held. Checks that each step
     * took: the double tap started Flight, and forward put the body in the flight pose.
     */
    private static void pilot(Minecraft mc) {
        int t = pilot++;
        var options = mc.options;
        options.keyJump.setDown(t == 0 || t == 1 || t == 4 || t == 5);
        if (t == 30) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.client.event.InputEvent
                .MouseScrollingEvent(0, 1, false, false, false, mc.mouseHandler.xpos(), mc.mouseHandler.ypos()));
        options.keyUp.setDown(t >= 32);
        String who = (host() ? "host" : "guest") + " (" + mc.player.getGameProfile().getName() + ")";
        if (t == 26) PreviewQuiet.check("HOSTED_CHECK", ClientFlightVisualState.isFlightEnabled(mc.player.getId()),
                who + " took off by pressing jump twice");
        if (t == 60) PreviewQuiet.check("HOSTED_CHECK", ClientFlightVisualState.isFlightActive(mc.player.getId())
                && ClientFlightVisualState.speedStep(mc.player.getId()) > 0, who + " cruises with a scroll notch and forward held"
                + " (speed " + ClientFlightVisualState.speedStep(mc.player.getId()) + ")");
    }

    private static void stopPilot(Minecraft mc) {
        pilot = -1;
        mc.options.keyJump.setDown(false);
        mc.options.keyUp.setDown(false);
    }

    private static void both(IntegratedServer server, java.util.function.BiConsumer<ServerPlayer, ServerPlayer> action) {
        server.execute(() -> {
            ServerPlayer h = server.getPlayerList().getPlayerByName(HOST), g = server.getPlayerList().getPlayerByName(GUEST);
            if (h == null || g == null) {
                PreviewQuiet.report("HOSTED_CHECK FAIL a player is missing from the hosted world");
                return;
            }
            PreviewQuiet.guard("hosted scene", () -> action.accept(h, g));
        });
    }

    /** The flyer starts on a circle round the watcher, facing along it at the slowest cruise; turning keeps it round. */
    private static void fly(ServerPlayer flyer, ServerPlayer watcher) {
        stand(watcher, 0, 0, 0);
        clear(flyer);
        flyer.teleportTo(flyer.serverLevel(), AT + .5 + RADIUS, -52, AT + .5, 0, 0);
        flyer.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        flyer.setOnGround(false);
        PlayerEnergyService.restore(flyer, 999);
        FlightService.toggleFlight(flyer);
        FlightService.setForwardInput(flyer, true);
        FlightService.changeSpeed(flyer, 1);
    }

    private static void land(ServerPlayer flyer) {
        clear(flyer);
        stand(flyer, 6, 0, 0);
    }

    private static void clear(ServerPlayer p) {
        DiveBombService.forget(p);
        FlightSkillService.forget(p);
        FlightService.stopForPowerRemoval(p);
        FlightDynamicsService.forget(p);
    }

    private static void stand(ServerPlayer p, double x, double z, float yaw) {
        p.teleportTo(p.serverLevel(), AT + x + .5, -60, AT + z + .5, yaw, 0);
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.resetFallDistance();
    }

    private static void tell(IntegratedServer server, String... lines) {
        server.execute(() -> {
            ServerPlayer g = server.getPlayerList().getPlayerByName(GUEST);
            if (g != null) tell(g, lines);
        });
    }

    private static void tell(ServerPlayer guest, String... lines) {
        for (String line : lines) guest.sendSystemMessage(Component.literal(PREFIX + line));
    }

    // ------------------------------------------------------------------
    // The guest: join, then do as the host's lines say
    // ------------------------------------------------------------------

    private static void guestTick(Minecraft mc) {
        if (!joined) {
            if (mc.player != null && mc.getConnection() != null) {
                joined = true;
                mc.options.pauseOnLostFocus = false;
                PreviewQuiet.report("HOSTED_CHECK the guest joined the host's world");
                lag(mc);
                return;
            }
            if (mc.screen instanceof DisconnectedScreen) {
                if (attempts >= JOIN_ATTEMPTS) {
                    PreviewQuiet.report("HOSTED_CHECK FAIL the guest could not join the host's world");
                    end();
                    return;
                }
                mc.setScreen(new TitleScreen());
                nextTry = ticks + 200;
            } else if (!(mc.screen instanceof ConnectScreen) && mc.level == null && ticks >= nextTry) {
                attempts++;
                mc.options.onboardAccessibility = false;
                String address = "127.0.0.1:" + port();
                ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                        new ServerData("Hosted world", address, ServerData.Type.LAN), false, null);
                nextTry = ticks + 600;
            }
            return;
        }
        if ((mc.player == null || mc.getConnection() == null) && ++gone > 100) {
            PreviewQuiet.report("HOSTED_CHECK FAIL the guest was disconnected before the host said it was done");
            end();
        }
    }

    @SubscribeEvent
    public static void heard(ClientChatReceivedEvent.System event) {
        if (!on() || host()) return;
        String text = event.getMessage().getString();
        if (!text.startsWith(PREFIX)) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        String[] words = text.substring(PREFIX.length()).split(" ");
        switch (words[0]) {
            case "fov" -> mc.options.fov().set(Integer.parseInt(words[1]));
            case "hud" -> mc.options.hideGui = words[1].equals("off");
            case "camera" -> mc.options.setCameraType(switch (words[1]) {
                case "back" -> CameraType.THIRD_PERSON_BACK;
                case "front" -> CameraType.THIRD_PERSON_FRONT;
                default -> CameraType.FIRST_PERSON;
            });
            case "look" -> look = words[1].equals("-") ? null : words[1];
            case "circle" -> circle = Float.parseFloat(words[1]);
            case "keys" -> {
                if (words.length > 1 && words[1].equals("-")) stopPilot(mc);
                else pilot = 0;
            }
            case "reload" -> mc.reloadResourcePacks();
            case "sample" -> {
                if (words[1].equals("-")) stopSampling();
                else startSampling(words[1]);
            }
            case "shoot" -> shoot(words[1], String.join(" ", java.util.Arrays.copyOfRange(words, 2, words.length)));
            case "done" -> {
                PreviewQuiet.report("HOSTED_CHECK the guest watched every scene");
                end();
            }
            default -> PreviewQuiet.report("HOSTED_CHECK FAIL the guest was sent a line it doesn't know: " + text);
        }
    }

    // ------------------------------------------------------------------
    // Both: looking, checking what is drawn, photographing
    // ------------------------------------------------------------------

    private static Player named(Minecraft mc, String name) {
        if (mc.level == null) return null;
        for (Player p : mc.level.players()) if (p.getGameProfile().getName().equals(name)) return p;
        return null;
    }

    private static void lookAt(Minecraft mc, String name) {
        Player target = named(mc, name);
        if (target == null || target == mc.player) return;
        var eye = mc.player.getEyePosition();
        var at = target.position().add(0, .9, 0).subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-at.x, at.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(at.y, at.horizontalDistance()));
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.setXRot(Mth.clamp(pitch, -90, 90));
        mc.player.xRotO = mc.player.getXRot();
        mc.player.setYHeadRot(yaw);
    }

    // ------------------------------------------------------------------
    // A slow connection, and watching a flight every tick
    // ------------------------------------------------------------------

    /**
     * Holds back everything the guest sends and receives by {@code heroes.check.lag} milliseconds each way (plus up to
     * half as much again at random, in order), as a relay such as Essential's adds: a hosted world reached over the
     * internet is never the instant connection a local check has.
     */
    private static void lag(Minecraft mc) {
        int lag = Integer.getInteger("heroes.check.lag", 0);
        if (lag <= 0) return;
        var channel = mc.getConnection().getConnection().channel();
        var random = new java.util.Random(7);
        // Two queues, each let out strictly in order by one timer: the bytes are compressed as a stream, and Netty's
        // timers alone may run two that fall due together in either order (the first try broke the stream so).
        channel.pipeline().addFirst("heroes_check_lag", new io.netty.channel.ChannelDuplexHandler() {
            private record Held(long due, Object msg, io.netty.channel.ChannelPromise promise) {}
            private final java.util.ArrayDeque<Held> in = new java.util.ArrayDeque<>(), out = new java.util.ArrayDeque<>();
            private long lastIn, lastOut;

            private long when(long last) {
                return Math.max(last, System.nanoTime() + (lag + random.nextInt(lag / 2 + 1)) * 1_000_000L);
            }

            private void release(io.netty.channel.ChannelHandlerContext ctx, java.util.ArrayDeque<Held> queue) {
                while (!queue.isEmpty() && queue.peek().due() <= System.nanoTime()) {
                    Held next = queue.poll();
                    if (next.promise() == null) ctx.fireChannelRead(next.msg());
                    else ctx.writeAndFlush(next.msg(), next.promise());
                }
                if (!queue.isEmpty()) ctx.executor().schedule(() -> release(ctx, queue),
                        Math.max(0, queue.peek().due() - System.nanoTime()), java.util.concurrent.TimeUnit.NANOSECONDS);
            }

            private void hold(io.netty.channel.ChannelHandlerContext ctx, java.util.ArrayDeque<Held> queue, Held held) {
                queue.add(held);
                if (queue.size() == 1) ctx.executor().schedule(() -> release(ctx, queue),
                        Math.max(0, held.due() - System.nanoTime()), java.util.concurrent.TimeUnit.NANOSECONDS);
            }

            @Override
            public void channelRead(io.netty.channel.ChannelHandlerContext ctx, Object msg) {
                hold(ctx, in, new Held(lastIn = when(lastIn), msg, null));
            }

            @Override
            public void write(io.netty.channel.ChannelHandlerContext ctx, Object msg, io.netty.channel.ChannelPromise promise) {
                hold(ctx, out, new Held(lastOut = when(lastOut), msg, promise));
            }

            @Override
            public void flush(io.netty.channel.ChannelHandlerContext ctx) {
                // Each held write flushes itself when its time comes.
            }
        });
        PreviewQuiet.report("HOSTED_CHECK the guest's connection is held back " + lag + " to " + (lag + lag / 2) + " ms each way");
    }

    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    private static void startSampling(String name) {
        sampled = name;
        samples = posed = 0;
        TRAIL.clear();
    }

    private static void sample(Minecraft mc) {
        Player p = named(mc, sampled);
        if (p == null) return;
        samples++;
        var frame = FlightPoseRenderer.frame(p, 1);
        if (frame != null && frame.pitch() > 45) posed++;
        TRAIL.add(p.position());
    }

    /**
     * Reports how the flight just sampled looked on this client: the share of ticks the flyer was drawn lying along it
     * (a flight pose that drops out shows as the body snapping upright), and how even the flyer's steps were (a flight
     * the server and the client argue over shows as steps that stall, jump or turn back).
     */
    private static void stopSampling() {
        if (sampled == null) return;
        String who = (host() ? "host" : "guest") + " watching " + sampled;
        int back = 0, stalls = 0;
        double total = 0, biggest = 0;
        for (int i = 1; i < TRAIL.size(); i++) {
            var step = TRAIL.get(i).subtract(TRAIL.get(i - 1));
            total += step.length();
            biggest = Math.max(biggest, step.length());
            if (step.length() < .05) stalls++;
            if (i > 1 && step.dot(TRAIL.get(i - 1).subtract(TRAIL.get(i - 2))) < 0) back++;
        }
        double mean = TRAIL.size() > 1 ? total / (TRAIL.size() - 1) : 0;
        PreviewQuiet.report(String.format(java.util.Locale.ROOT,
                "HOSTED_CHECK %s: posed %d of %d ticks; steps mean %.2f, biggest %.2f, %d stalls, %d turned back",
                who, posed, samples, mean, biggest, stalls, back));
        PreviewQuiet.check("HOSTED_CHECK", samples > 20 && posed >= samples * 9 / 10, who + " stays in the flight pose");
        // Another player's steps arrive as the connection brings them, so a slow one shows them bunched whatever the
        // mod does: only one's own flight, which the server steers every tick, is held to even steps.
        if (mc().player != null && sampled.equals(mc().player.getGameProfile().getName()))
            PreviewQuiet.check("HOSTED_CHECK", stalls <= samples / 10 && back <= samples / 10, who + " flies on smoothly");
        sampled = null;
    }

    /** Checks what this client is about to draw ("fly NAME", "pose NAME POSE"), then photographs the next frame. */
    private static void shoot(String file, String expect) {
        Minecraft mc = Minecraft.getInstance();
        String who = (host() ? "host" : "guest") + " sees ";
        String[] words = expect.split(" ");
        Player p = words.length > 1 ? named(mc, words[1]) : null;
        if (p == null) {
            PreviewQuiet.report("HOSTED_CHECK FAIL " + file + ": " + (words.length > 1 ? words[1] : "nobody") + " isn't in this client's world");
        } else if (words[0].equals("fly")) {
            var frame = FlightPoseRenderer.frame(p, 1);
            PreviewQuiet.check("HOSTED_CHECK", ClientFlightVisualState.isFlightActive(p.getId()),
                    who + words[1] + "'s flight as active (" + file + ")");
            PreviewQuiet.check("HOSTED_CHECK", frame != null && frame.pitch() > 45 && !p.onGround(),
                    who + words[1] + " drawn lying along the flight (" + file + "): frame " + frame + ", on ground " + p.onGround());
        } else if (words[0].equals("pose")) {
            ArmPose shown = ClientArmPoseState.get(p.getId());
            PreviewQuiet.check("HOSTED_CHECK", shown != null && shown.name().equals(words[2]),
                    who + words[1] + "'s " + words[2] + " gesture (" + file + "): shown " + shown);
        }
        capture = file;
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("HOSTED_CHECK photographed " + capture);
        } catch (Exception e) {
            PreviewQuiet.report("HOSTED_CHECK FAIL could not photograph " + capture + ": " + e);
        }
        capture = null;
    }

    private static void end() {
        ended = true;
        PreviewQuiet.quit();
    }
}
