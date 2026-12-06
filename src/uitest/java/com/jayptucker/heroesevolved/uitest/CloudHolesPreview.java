package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.sky.ClientCloudHoles;
import com.jayptucker.heroesevolved.client.sky.VanillaCloudHoles;
import com.jayptucker.heroesevolved.compat.createsky.CreateSkyHoles;
import com.jayptucker.heroesevolved.sky.CloudHoleCommands;
import com.jayptucker.heroesevolved.sky.CloudHoles;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Holes in the clouds (Trello #221), photographed: a flyer going through the layer and the tunnel it leaves, a shot at
 * the sky, a blast seen from straight under it, a nuke's shockwave ring from below and above, and a tornado's eye. Each
 * has a "before" from the same camera, then "opening" and "wide". The admin console's clear comes last. Each scene is
 * placed over thick cloud, found by reading vanilla's cloud texture where the clouds have drifted to
 * ({@link #densest}), so every hole cuts through cloud rather than open sky. The blast is shot from straight under its
 * centre, and its hole must sit dead centre in the frame, which shows holes are cut where they were torn. The flyer is
 * the client's own player steered along a path, so its tunnel comes from the same movement tracking every flyer uses. Run
 * with {@code ./gradlew runClient --init-script tools/cloud-holes-preview.init.gradle} (add {@code -PcreateSky} for
 * Create: Sky's 3D clouds, into {@code build/cloud-holes-preview-createsky/}); shots land in
 * {@code build/cloud-holes-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CloudHolesPreview {
    private static final int PHOTOS = 29;
    private static final String P = "CLOUD_HOLES_PREVIEW";
    private static boolean started;
    private static int ticks, age, photos, flight = -1;
    private static String pending;
    /** The clouds' base height and the height to fly through them, read once the world is up. */
    private static float base = 192, through = 194;
    private static boolean volumetric;
    /** The cloud texture, read to place each scene over thick cloud (vanilla clouds only). */
    private static NativeImage sky;
    private static float drift;

    /** Each scene's centre where the clouds are thick: the tunnel's middle, the shot's crossing, the blast, ring, eye. */
    private static Vec3 tunnel = new Vec3(700, 0, 40), shotAt = new Vec3(1000, 0, 40), blastAt = new Vec3(1300, 0, 40),
            ringAt = new Vec3(1700, 0, 40), eyeAt = new Vec3(2100, 0, 40), slant = new Vec3(700, 0, 400);
    /** The flight being flown: its corners, and how fast it goes along them in blocks a tick. */
    private static Vec3[] way;
    private static double pace = 1.5;
    private static final double TUNNEL_HALF = 60;
    /** The shot climbs east, steeply: 6 across for 16 up. */
    private static final Vec3 SHOT_DIR = new Vec3(6, 16, 0).normalize();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.cloudholes"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report(P + " FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) { mc.execute(() -> TempestCamera.fix(at, look)); }

    private static void shot(String name) { pending = "clouds-" + (volumetric ? "createsky-" : "") + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.cloudStatus().set(CloudStatus.FANCY);
            mc.options.renderDistance().set(16);
            mc.options.fov().set(90);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("CloudHoles-" + System.currentTimeMillis(),
                    new LevelSettings("Cloud holes preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(221L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age % 10 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                move(p, new Vec3(700.5, 120, -100.5));
            });
            return;
        }
        if (age < 160) return;
        script(mc, age - 160);
    }

    /** The flyer: the client's own player is steered along the path each tick, before it moves, so it flies there. */
    @SubscribeEvent public static void steer(ClientTickEvent.Pre e) {
        var mc = Minecraft.getInstance();
        if (!on() || flight < 0 || mc.player == null) return;
        Vec3 next = path(flight + 1);
        if (next == null) { flight = -1; mc.player.setDeltaMovement(Vec3.ZERO); return; }
        mc.player.getAbilities().flying = true;
        mc.player.setDeltaMovement(next.subtract(mc.player.position()));
        flight++;
    }

    /** The level flight: climbing into the clouds, straight through them, and climbing out of the top. */
    private static Vec3[] level() {
        double x0 = tunnel.x - TUNNEL_HALF, x1 = tunnel.x + TUNNEL_HALF, z = tunnel.z;
        return new Vec3[]{new Vec3(x0 - 30, base - 24, z), new Vec3(x0, through, z), new Vec3(x1, through, z),
                new Vec3(x1 + 30, through + (volumetric ? 60 : 26), z)};
    }

    /**
     * The angled flight: a steep climb up through the clouds and out of the top (about 45 degrees in Create: Sky's deep
     * clouds, 30 in vanilla's thin layer), then a dive back down through them further on.
     */
    private static Vec3[] angled() {
        double top = volumetric ? base + 120 : base + 40, low = base - 50, z = slant.z;
        return new Vec3[]{new Vec3(slant.x - 150, low, z), new Vec3(slant.x, top, z), new Vec3(slant.x + 150, low, z)};
    }

    /** Where the climb crosses into the clouds (their base in Create: Sky, the layer in vanilla's). */
    private static Vec3 crossing() {
        Vec3[] w = angled();
        double y = base + (volumetric ? 10 : 2);
        return w[0].add(w[1].subtract(w[0]).scale((y - w[0].y) / (w[1].y - w[0].y)));
    }

    /** Which way the climb goes. */
    private static Vec3 climb() {
        Vec3[] w = angled();
        return w[1].subtract(w[0]).normalize();
    }

    /** Where the flyer is {@code k} ticks into the flight along {@link #way}; null once it is done. */
    private static Vec3 path(int k) {
        if (way == null) return null;
        double left = k * pace;
        for (int i = 0; i < way.length - 1; i++) {
            double leg = way[i].distanceTo(way[i + 1]);
            if (left <= leg) return way[i].add(way[i + 1].subtract(way[i]).scale(left / leg));
            left -= leg;
        }
        return null;
    }

    private static Vec3 under(Vec3 c, double dx, double below, double dz) { return new Vec3(c.x + dx, base - below, c.z + dz); }

    private static Vec3 cloud(Vec3 c) { return new Vec3(c.x, through, c.z); }

    /** Where the sonic boom goes off: east of the shot, in the middle of the clouds. */
    private static Vec3 boomAt() { return new Vec3(shotAt.x + 140, 0, shotAt.z + 40); }

    /** The boom goes off just under the clouds' base, so its hole bites up into them and its ring hangs below. */
    private static Vec3 boomPoint() { return new Vec3(boomAt().x, base + (volumetric ? 6 : 2), boomAt().z); }

    private static Vec3 overhead(Vec3 c) { return new Vec3(c.x, base + 200, c.z + 0.01); }

    /**
     * Each scene's camera from below: steep enough (30 to 50 degrees up) that the cloud layer reads as a ceiling with
     * the hole in it, not a sliver on the horizon (the first run's shallow views hid every hole).
     */
    private static void tunnelCam(Minecraft mc) { camera(mc, under(tunnel, -14, 34, -16), new Vec3(tunnel.x + 24, through, tunnel.z)); }
    private static void shotCam(Minecraft mc) { camera(mc, under(shotAt, -20, 40, -25), cloud(shotAt)); }
    private static void blastSideCam(Minecraft mc) { camera(mc, under(blastAt, -80, 60, -60), cloud(blastAt)); }
    private static void ringCam(Minecraft mc) { camera(mc, under(ringAt, -110, 70, -110), cloud(ringAt)); }
    private static void eyeCam(Minecraft mc) { camera(mc, under(eyeAt, -30, 45, -30), cloud(eyeAt)); }

    // ---------------------------------------------------------------- finding thick cloud

    /** Whether vanilla's cloud texture has cloud over {@code x, z} now (the same cell mapping the hole shader uses). */
    private static boolean cloudy(double x, double z) {
        int u = Math.floorMod((int) Math.floor((x + drift) / 12), 256), v = Math.floorMod((int) Math.floor(z / 12 + .33), 256);
        return (sky.getPixelRGBA(u, v) >>> 24) > 25;
    }

    /** How much of a disc of radius {@code r} round {@code x, z} is cloud, 0 to 1. */
    private static double cover(double x, double z, double r) {
        int in = 0, all = 0;
        double step = Math.max(6, r / 10);
        for (double dx = -r; dx <= r; dx += step)
            for (double dz = -r; dz <= r; dz += step) {
                if (dx * dx + dz * dz > r * r) continue;
                all++;
                if (cloudy(x + dx, z + dz)) in++;
            }
        return all == 0 ? 0 : in / (double) all;
    }

    /** The point near {@code near} (within 100 blocks east-west and 400 north-south) with the thickest cloud within {@code r}. */
    private static Vec3 densest(Vec3 near, double r) {
        Vec3 best = near;
        double most = -1;
        for (double x = near.x - 100; x <= near.x + 100; x += 12)
            for (double z = near.z - 400; z <= near.z + 400; z += 12) {
                double c = cover(x, z, r);
                if (c > most) { most = c; best = new Vec3(x, 0, z); }
            }
        System.out.println(P + " thickest cloud near " + (int) near.x + " is at " + (int) best.x + ", " + (int) best.z + ": " + Math.round(most * 100) + "% cover in " + (int) r);
        return best;
    }

    /** The straight east-west flight through the most cloud near {@code near}. */
    private static Vec3 densestLine(Vec3 near) {
        Vec3 best = near;
        double most = -1;
        for (double x = near.x - 100; x <= near.x + 100; x += 12)
            for (double z = near.z - 400; z <= near.z + 400; z += 12) {
                int in = 0;
                for (double dx = -TUNNEL_HALF; dx <= TUNNEL_HALF; dx += 6)
                    for (double dz = -12; dz <= 12; dz += 6) if (cloudy(x + dx, z + dz)) in++;
                if (in > most) { most = in; best = new Vec3(x, 0, z); }
            }
        System.out.println(P + " thickest line near " + (int) near.x + " is at " + (int) best.x + ", " + (int) best.z + ": " + (int) most + " of 105");
        return best;
    }

    private static void place(Minecraft mc) {
        try (var in = mc.getResourceManager().getResourceOrThrow(ResourceLocation.withDefaultNamespace("textures/environment/clouds.png")).open()) {
            sky = NativeImage.read(in);
            // The clouds drift east about 15 blocks while the scenes run: aim for where they will be half way through.
            drift = VanillaCloudHoles.drift() + 8;
            tunnel = densestLine(tunnel);
            shotAt = densest(shotAt, 40);
            blastAt = densest(blastAt, 80);
            ringAt = densest(ringAt, 130);
            eyeAt = densest(eyeAt, 50);
            // The angled flight's climb must cross thick cloud: centre the scene so its crossing lands on some. It runs
            // last, by when the clouds have drifted about 20 blocks.
            drift = VanillaCloudHoles.drift() + 20;
            Vec3 offset = slant.subtract(crossing());
            slant = densest(crossing(), 30).add(offset.x, 0, offset.z);
            sky.close();
        } catch (java.io.IOException | RuntimeException failed) {
            PreviewQuiet.report(P + " FAIL could not read the cloud texture: " + failed);
        }
    }

    // ---------------------------------------------------------------- the scenes

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> {
                float[] band = CreateSkyHoles.band();
                volumetric = band != null;
                // Create: Sky's overcast deck lies from its base to 24 to 80 blocks above it: fly through its middle.
                if (volumetric) { base = band[0] + 8; through = base + 40; }
                else if (mc.level != null) { base = mc.level.effects().getCloudHeight(); through = base + 2; place(mc); }
                System.out.println(P + " clouds " + (volumetric ? "Create: Sky" : "vanilla") + " at " + base + ", shader broken " + VanillaCloudHoles.broken());
                if (!volumetric && VanillaCloudHoles.broken()) PreviewQuiet.report(P + " FAIL the clouds shader did not load");
                if (volumetric) PreviewQuiet.check(P, CreateSkyHoles.patched() > 0, "Create: Sky's cloud march carries our holes ("
                        + CreateSkyHoles.patched() + " programs)");
                server(mc, p -> move(p, under(tunnel, -60, 60, -100)));
                tunnelCam(mc);
            }
            case 8 -> shot("01-tunnel-before");
            // ---- A flyer through the clouds ----
            case 10 -> { way = level(); pace = 1.5; server(mc, p -> move(p, path(0))); }
            case 14 -> flight = 0;
            case 66 -> shot("02-flying-through");
            case 130 -> {
                int holes = ClientCloudHoles.all().size();
                System.out.println(P + " tunnel holes " + holes + ", flight " + flight);
                PreviewQuiet.check(P, holes >= 2, "a flyer through the clouds leaves a tunnel (" + holes + " pieces)");
                shot("03-tunnel");
            }
            // ---- A shot at the sky ----
            case 135 -> {
                server(mc, p -> move(p, under(shotAt, -40, 70, -60)));
                shotCam(mc);
            }
            case 142 -> shot("04-shot-before");
            case 144 -> server(mc, p -> {
                Vec3 cross = new Vec3(shotAt.x, base + 2, shotAt.z);
                Vec3 from = cross.subtract(SHOT_DIR.scale(80 / SHOT_DIR.y));
                CloudHoles.shot(p.serverLevel(), from, from.add(SHOT_DIR.scale(16)), 10, 34);
            });
            case 184 -> shot("05-shot-opening");
            // ---- A blast, from straight under it ----
            case 186 -> {
                server(mc, p -> move(p, under(blastAt, 0, 60, -40)));
                camera(mc, under(blastAt, 0, 50, 0), overhead(blastAt));
            }
            case 192 -> shot("06-blast-before");
            case 194 -> server(mc, p -> say(CloudHoleCommands.tear(p.serverLevel(), new Vec3(blastAt.x, -60, blastAt.z), 1)));
            case 224 -> shot("07-blast-opening");
            // ---- A nuke's shockwave ring ----
            case 226 -> {
                server(mc, p -> move(p, under(ringAt, -120, 60, -120)));
                ringCam(mc);
            }
            case 232 -> shot("08-ring-before");
            case 234 -> server(mc, p -> say(CloudHoleCommands.tear(p.serverLevel(), new Vec3(ringAt.x, -60, ringAt.z), 2)));
            case 264 -> shot("09-ring-opening");
            // ---- A tornado's eye ----
            case 266 -> {
                server(mc, p -> move(p, under(eyeAt, -40, 60, -50)));
                eyeCam(mc);
            }
            case 272 -> shot("10-eye-before");
            case 274 -> server(mc, p -> say(CloudHoleCommands.tear(p.serverLevel(), new Vec3(eyeAt.x, -60, eyeAt.z), 3)));
            case 314 -> {
                int holes = ClientCloudHoles.all().size();
                PreviewQuiet.check(P, holes >= 6, "the server's four holes reached this client (" + holes + " holes in all)");
                shot("11-eye-opening");
            }
            // ---- A sonic boom inside the clouds: a round hole thrown out into a ring ----
            case 316 -> {
                server(mc, p -> move(p, under(boomAt(), -50, 50, -60)));
                camera(mc, under(boomAt(), -50, 40, -60), cloud(boomAt()));
            }
            case 322 -> shot("23-boom-before");
            case 324 -> server(mc, p -> CloudHoles.burst(p.serverLevel(), boomPoint(), new Vec3(1, 0, .3)));
            case 384 -> shot("24-boom");
            // ---- Widened (shots open over 12 s, blasts over 7 s, eyes over 10 s) ----
            case 440 -> { server(mc, p -> move(p, under(tunnel, -60, 60, -100))); tunnelCam(mc); }
            case 446 -> shot("12-tunnel-wide");
            case 448 -> camera(mc, new Vec3(tunnel.x - 20, through + (volumetric ? 220 : 34), tunnel.z - 30), new Vec3(tunnel.x + 24, through, tunnel.z));
            case 454 -> shot("13-tunnel-above");
            case 456 -> { server(mc, p -> move(p, under(shotAt, -40, 70, -60))); shotCam(mc); }
            case 462 -> shot("14-shot-wide");
            case 464 -> { server(mc, p -> move(p, under(blastAt, 0, 60, -40))); camera(mc, under(blastAt, 0, 50, 0), overhead(blastAt)); }
            case 470 -> shot("15-blast-overhead-wide");
            case 472 -> blastSideCam(mc);
            case 478 -> shot("16-blast-side");
            case 480 -> { server(mc, p -> move(p, under(ringAt, -120, 60, -120))); ringCam(mc); }
            case 486 -> shot("17-ring-wide");
            case 488 -> camera(mc, new Vec3(ringAt.x - 90, base + (volumetric ? 260 : 110), ringAt.z - 150), cloud(ringAt));
            case 494 -> shot("18-ring-above");
            case 496 -> { server(mc, p -> move(p, under(eyeAt, -40, 60, -50))); eyeCam(mc); }
            case 502 -> shot("19-eye-wide");
            // ---- The admin console's clear fills them all at once ----
            case 504 -> { server(mc, p -> move(p, under(blastAt, 0, 60, -40))); camera(mc, under(blastAt, 0, 50, 0), overhead(blastAt)); }
            case 510 -> shot("20-blast-before-clear");
            case 512 -> server(mc, p -> say("cleared for " + CloudHoles.clear(p.getServer()) + " player(s)"));
            case 518 -> {
                PreviewQuiet.check(P, ClientCloudHoles.all().isEmpty(), "the admin clear fills every hole (" + ClientCloudHoles.all().size() + " left)");
                shot("21-blast-cleared");
            }
            case 520 -> blastSideCam(mc);
            case 526 -> shot("22-blast-side-cleared");
            case 530 -> {
                System.out.println(P + " frames cut " + VanillaCloudHoles.framesCut());
                if (!volumetric) PreviewQuiet.check(P, VanillaCloudHoles.framesCut() > 0, "vanilla's clouds were drawn with holes cut");
            }
            // ---- An angled flight: a steep climb up through the clouds and a dive back down ----
            case 532 -> {
                way = angled();
                pace = 2.5;
                server(mc, p -> move(p, path(0)));
                camera(mc, new Vec3(slant.x - 20, base - 70, slant.z - 190), new Vec3(slant.x, base + 10, slant.z));
            }
            case 536 -> flight = 0;
            case 596 -> shot("25-angled-climb");
            case 716 -> {
                int slanted = 0;
                for (ClientCloudHoles.Hole h : ClientCloudHoles.all()) {
                    double len = h.a.distanceTo(h.b);
                    if (len > 4 && Math.abs(h.b.y - h.a.y) / len > .45) slanted++;
                }
                System.out.println(P + " angled tunnel pieces " + slanted + " of " + ClientCloudHoles.all().size() + ", flight " + flight);
                PreviewQuiet.check(P, slanted >= 2, "a flyer climbing and diving through the clouds leaves slanted tunnels (" + slanted + ")");
                // Straight up the climb's tunnel from below, on its line: it reads as a ring of lit cloud round the sky.
                camera(mc, crossing().subtract(climb().scale(volumetric ? 60 : 40)), crossing().add(climb().scale(30)));
            }
            case 722 -> shot("26-angled-up-the-tunnel");
            // From the side and below, where the climb went in.
            case 890 -> camera(mc, new Vec3(crossing().x - 25, base - 45, crossing().z - 60), crossing().add(15, 8, 0));
            case 896 -> shot("27-angled-side");
            case 898 -> camera(mc, crossing().subtract(climb().scale(volumetric ? 60 : 40)), crossing().add(climb().scale(30)));
            case 902 -> shot("28-angled-up-wide");
            case 904 -> camera(mc, new Vec3(slant.x - 40, base + (volumetric ? 260 : 90), slant.z - 170), new Vec3(slant.x, base + 30, slant.z));
            case 910 -> shot("29-angled-above");
            case 914 -> {
                System.out.println(P + "_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report(P + " FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    private static void say(String line) { System.out.println(P + " " + line); }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("CLOUD_HOLES_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report(P + " FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
