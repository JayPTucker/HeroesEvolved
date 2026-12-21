package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.client.FlightRollClient;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SurfaceWake;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.FlightDynamicsService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.flight.SoundBarrier;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Flight low over water (December 2026): the wake at the slowest and the top cruise from the side, behind and above, too
 * high to raise any, a hard turn, a hover, a dive into the water, a Skyburst, first person and dusk; then lava and sand.
 * Last, an empath with a copy of Flight takes off on their Echo and rolls on the real Movement and strafe keys. Run with
 * {@code ./gradlew runClient --init-script tools/flight-water-preview.init.gradle}; photographs land in
 * {@code build/flight-water-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FlightWaterPreview {
    private static final String TAG = "FLIGHT_WATER_PREVIEW";
    /** Three pools side by side running east from here: water, then lava, then sand. */
    private static final int X = 200, WATER = 200, LAVA = 290, SAND = 330, LONG = 300;
    /** The water's surface: a full source block's, in the top layer of the flat world. */
    private static final double SURFACE = -61 + 8 / 9D;
    private static final int START = 330;

    private static boolean started;
    private static int startup, age;
    private static String pending;
    /** The camera riding with the flyer (seat and aim from their drawn feet), or standing where {@link #stand} put it. */
    private static Vec3 seat, aim, stand, look;
    private static float slow, top, high;
    private static volatile int rolled;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.flightwater"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard(TAG, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static ServerLevel world(ServerPlayer p) { return p.getServer().overworld(); }

    private static void stage(ServerPlayer p) {
        var world = world(p);
        for (int cx = (X - 32) >> 4; cx <= (X + LONG + 32) >> 4; cx++)
            for (int cz = (WATER - 64) >> 4; cz <= (SAND + 32) >> 4; cz++)
                world.setChunkForced(cx, cz, true);
        fill(world, WATER - 40, WATER + 40, Blocks.WATER);
        fill(world, LAVA - 14, LAVA + 14, Blocks.LAVA);
        fill(world, SAND - 14, SAND + 14, Blocks.SAND);
        p.teleportTo(world, X + .5, -50, WATER + .5, -90, 0);
        System.out.println(TAG + " staged in " + p.level().dimension().location() + " over " + world.getBlockState(new BlockPos(X, -61, WATER)));
    }

    private static void fill(ServerLevel world, int z0, int z1, Block block) {
        var at = new BlockPos.MutableBlockPos();
        for (int x = X - 20; x < X + LONG; x++) for (int z = z0; z <= z1; z++) for (int y = -63; y <= -61; y++)
            world.setBlock(at.set(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** A flyer {@code above} the surface at the start of the pool centred on {@code z}, facing east, at a wheel step. */
    private static void fly(ServerPlayer p, double above, double z, int step, boolean forward, float pitch) {
        FlightDynamicsService.forget(p);
        FlightService.stopForPowerRemoval(p);
        SoundBarrier.forget(p);
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 999);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.teleportTo(world(p), X + .5, SURFACE + above, z + .5, -90, pitch);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.setOnGround(false);
        FlightService.toggleFlight(p);
        FlightService.setForwardInput(p, forward);
        for (int i = 0; i < step; i++) FlightService.changeSpeed(p, 1);
    }

    private static void ride(Vec3 seatOffset, Vec3 aimOffset) { seat = seatOffset; aim = aimOffset; stand = null; }
    private static void stand(Vec3 at, Vec3 toward) { stand = at; look = toward; seat = null; }

    @SubscribeEvent public static void camera(RenderFrameEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (!on() || mc.player == null) return;
        if (stand != null) TempestCamera.fix(stand, look);
        else if (seat != null) {
            Vec3 at = mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false));
            TempestCamera.fix(at.add(seat), at.add(aim));
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(12);
            mc.options.fov().set(80);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("FlightWater-" + System.currentTimeMillis(),
                    new LevelSettings("Flight water preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            ClientScreenTintState.clear();
            server(mc, p -> {
                CryoChamberService.release(p);
                own(p, ModAbilities.FLIGHT_ID);
                stage(p);
                world(p).setDayTime(4000);
            });
            return;
        }
        if (age < START) return;
        if (age % 20 == 0) ClientScreenTintState.clear();
        server(mc, p -> PlayerEnergyService.restore(p, 999));
        script(mc, age - START);
    }

    private static void own(ServerPlayer p, net.minecraft.resources.ResourceLocation power) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setLevel(p, 5);
        PlayerPowerSyncService.sync(p);
    }

    /** Starts a pass; every scene is a fresh flight from the west end of its pool. */
    private static void pass(Minecraft mc, double above, double z, int step, boolean forward, float pitch) {
        mc.options.keyUp.setDown(forward);
        mc.player.setYRot(-90);
        mc.player.setXRot(pitch);
        server(mc, p -> fly(p, above, z, step, forward, pitch));
    }

    private static float spray(Minecraft mc) { return SurfaceWake.sprayHeight(mc.player.getId()); }

    /** The tick the running scene began, and the next one to be laid out. */
    private static int scene, at;

    /** Whether the scene {@code ticks} long being laid out is the one running; {@code scene} is then its own clock. */
    private static boolean during(int t, int ticks) {
        boolean now = t >= at && t < at + ticks;
        if (now) scene = t - at;
        at += ticks;
        return now;
    }

    private static final Vec3 BESIDE = new Vec3(-7, 3, 16), BESIDE_AIM = new Vec3(-7, 1.5, 0);

    /** One pass with one photograph {@code shot} ticks in, and a few ticks after for the capture to finish. */
    private static void photograph(Minecraft mc, int t, String name, int shot, Vec3 from, Vec3 to, double above, double z, int step) {
        if (!during(t, shot + 5)) return;
        if (scene == 0) { ride(from, to); pass(mc, above, z, step, true, 0); }
        if (scene == shot) { pending = name; unbroken(mc, name, 25); }
    }

    /** Cuts seen in the steady passes, and those there before the barrier broke (its pass has only just begun). */
    private static int breaks, cutsAtBarrier;

    /** A steady pass must leave one unbroken wake over its last {@code ticks}. */
    private static void unbroken(Minecraft mc, String name, int ticks) {
        int cuts = SurfaceWake.breaks(mc.player.getId(), ticks);
        if (cuts > 0) System.out.println(TAG + " " + name + " wake cut " + cuts + " times");
        breaks += cuts;
    }

    private static void script(Minecraft mc, int t) {
        at = 0;
        // 1. The slowest cruise, a block over the water, then the top one: from the side, the ordinary view behind,
        // ahead looking back, and high above for the foam. A capture stalls the game, so each view is a pass of its own.
        photograph(mc, t, "flight-water-01-slow.png", 36, new Vec3(-3, 2, 8), new Vec3(-3, .3, 0), 1, WATER, 1);
        if (scene == 36 && t < at) slow = spray(mc);
        int before = at;
        photograph(mc, t, "flight-water-02-top-side.png", 48, BESIDE, BESIDE_AIM, 1, WATER, 4);
        if (t >= before && t < at && scene == 48) top = spray(mc);
        photograph(mc, t, "flight-water-03-top-behind.png", 46, new Vec3(-4, 2.2, 0), new Vec3(6, 1, 0), 1, WATER, 4);
        photograph(mc, t, "flight-water-04-top-ahead.png", 46, new Vec3(7, 2.4, 5), new Vec3(-5, 1, 0), 1, WATER, 4);
        photograph(mc, t, "flight-water-05-top-above.png", 46, new Vec3(-14, 17, 12), new Vec3(-15, 0, 0), 1, WATER, 4);

        // 2. The barrier breaking a block and a half up, from a still camera beside the spot.
        if (during(t, 50)) {
            if (scene == 0) {
                barrierAt = -1;
                stand(new Vec3(X + 6, SURFACE + 5, WATER + 17), new Vec3(X + 14, SURFACE + 1, WATER));
                pass(mc, 1.5, WATER, 4, true, 0);
            }
            server(mc, p -> booms = SoundBarrier.booms(p));
            if (scene > 4 && booms > 0 && barrierAt < 0) { barrierAt = scene; cutsAtBarrier = SurfaceWake.breaks(mc.player.getId(), 15); }
            if (barrierAt > 0 && scene == barrierAt + 5) { pending = "flight-water-06-barrier.png"; unbroken(mc, pending, 20); breaks -= cutsAtBarrier; }
        }

        // 3. The top speed, too high: nothing.
        before = at;
        photograph(mc, t, "flight-water-07-too-high.png", 40, new Vec3(-7, 1, 18), new Vec3(-5, -4, 0), 13, WATER, 4);
        if (t >= before && t < at && scene == 40) high = spray(mc);

        // 4. A hard turn, from above the outside of it.
        if (during(t, 48)) {
            if (scene == 0) { ride(new Vec3(-4, 9, -15), new Vec3(-2, .5, 0)); pass(mc, 1, WATER - 24, 3, true, 0); }
            if (scene >= 28 && scene < 42) {
                float yaw = -90 + (scene - 27) * 6;
                mc.player.setYRot(yaw);
                server(mc, p -> p.setYRot(yaw));
            }
            if (scene == 40) pending = "flight-water-08-turn.png";
        }

        // 5. A hover, a Skyburst off the surface (its ring, then its wake), then a dive straight in.
        if (during(t, 40)) {
            if (scene == 0) { stand(new Vec3(X - 3.5, SURFACE + 2.6, WATER + 5.5), new Vec3(X + .5, SURFACE + .8, WATER + .5)); pass(mc, 1.1, WATER, 0, false, 0); }
            if (scene == 32) pending = "flight-water-09-hover.png";
        }
        skyburst(mc, t, "flight-water-11-skyburst-front.png", 5, true);
        skyburst(mc, t, "flight-water-12-skyburst.png", 9, false);
        if (during(t, 60)) {
            if (scene == 0) { splashAt = -1; stand(new Vec3(X + 8, SURFACE + 3, WATER + 11), new Vec3(X + 14, SURFACE + 2, WATER)); pass(mc, 14, WATER, 3, true, 42); }
            if (scene > 2 && SurfaceWake.splashes() > 0 && splashAt < 0) splashAt = scene;
            if (splashAt > 0 && scene == splashAt + 3) pending = "flight-water-10-dive-a.png";
            if (splashAt > 0 && scene == splashAt + 12) pending = "flight-water-10-dive-b.png";
            if (scene == 59 && splashAt > 0) dives++;
        }
        // Twice more, steeper: whether a crown goes up must not hang on where in a tick the frame falls.
        for (int again = 0; again < 2; again++) if (during(t, 50)) {
            if (scene == 0) { splashAt = -1; pass(mc, 9 + again * 1.7, WATER, 4, true, 55 + again * 20); }
            if (scene > 2 && SurfaceWake.splashes() > 0 && splashAt < 0) splashAt = scene;
            if (scene == 49 && splashAt > 0) dives++;
        }
        if (t == at) PreviewQuiet.check(TAG, dives == 3, "every dive throws up a crown: " + dives + " of 3");

        // 6. First person, then dusk.
        if (during(t, 52)) {
            if (scene == 0) {
                seat = stand = null;
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                pass(mc, 1, WATER, 4, true, 0);
            }
            if (scene == 46) pending = "flight-water-13-first-person.png";
            if (scene == 51) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); server(mc, p -> world(p).setDayTime(12900)); }
        }
        photograph(mc, t, "flight-water-14-dusk.png", 46, BESIDE, BESIDE_AIM, 1, WATER, 4);
        if (t == at) server(mc, p -> world(p).setDayTime(4000));

        // 7. Lava and sand.
        photograph(mc, t, "flight-water-15-lava.png", 46, new Vec3(-5, 3, 12), new Vec3(-5, 1.2, 0), 1.2, LAVA, 4);
        photograph(mc, t, "flight-water-16-sand.png", 46, new Vec3(-5, 3, 12), new Vec3(-5, 1.2, 0), 1.2, SAND, 4);
        if (t == at) {
            PreviewQuiet.check(TAG, slow > .2F && top > slow * 2, String.format(Locale.ROOT, "faster is bigger: %.2f blocks slow, %.2f at the top", slow, top));
            PreviewQuiet.check(TAG, burst > top * 1.5F, String.format(Locale.ROOT, "a Skyburst throws the most: %.2f blocks", burst));
            PreviewQuiet.check(TAG, breaks == 0, "every steady wake is unbroken (" + breaks + " cuts)");
            PreviewQuiet.check(TAG, high == 0, "thirteen blocks up raises none");
        }

        // 8. An empath's copy of Flight, on the real keys: Echo I takes off, Movement and a direction roll.
        int e = t - at;
        if (e == 2) {
            mc.options.keyUp.setDown(false);
            ride(new Vec3(-3, 1.6, 6), new Vec3(0, .9, 0));
            server(mc, p -> {
                FlightService.stopForPowerRemoval(p);
                own(p, ModAbilities.MIMICRY_ID);
                MimicryService.remember(p, ModAbilities.FLIGHT_ID, 5);
                p.teleportTo(world(p), X + .5, SURFACE + 2, WATER + .5, -90, 0);
                p.setDeltaMovement(Vec3.ZERO);
                p.setOnGround(false);
                AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false);
                AbilityUseService.releaseAssignedAction(p, AbilitySlot.PRIMARY);
                PlayerPowerSyncService.sync(p);
            });
        }
        if (e == 38) PreviewQuiet.check(TAG, FlightRollClient.status() == FlightRollClient.RollStatus.READY,
                "the empath's ROLL ring is ready (" + FlightRollClient.status() + ")");
        roll(mc, e, 42, GLFW.GLFW_KEY_A, 1, "left");
        roll(mc, e, 72, GLFW.GLFW_KEY_D, 2, "right");
        roll(mc, e, 102, GLFW.GLFW_KEY_S, 4, "backflip");
        if (e == 50) pending = "flight-water-17-empath-rolls.png";
        if (e == 132) {
            seat = null;
            TempestCamera.fix(null, null);
            PreviewQuiet.quit();
        }
    }

    /** A full Skyburst a block over the water, photographed {@code after} ticks from its release. */
    private static void skyburst(Minecraft mc, int t, String name, int after, boolean still) {
        if (!during(t, 52)) return;
        if (scene == 0) {
            if (still) stand(new Vec3(X - 5, SURFACE + 6, WATER + 15), new Vec3(X + 5, SURFACE + 1, WATER));
            else ride(new Vec3(-14, 6, 26), new Vec3(-14, 2.5, 0));
            pass(mc, 1.2, WATER, 0, false, 0);
        }
        // A few ticks after the reset: the press is refused in the tick of the teleport.
        if (scene == 8) server(mc, p -> { FlightDynamicsService.addMomentum(p, 100); FlightDynamicsService.pressSkyburst(p); });
        if (scene == 38) server(mc, FlightDynamicsService::releaseSkyburst);
        if (scene == 38 + after) { pending = name; burst = spray(mc); }
    }

    private static float burst;
    private static int dives;
    private static int barrierAt = -1;
    private static volatile int booms;
    private static int splashAt = -1;

    /** Holds Movement and taps a direction at {@code at}; the server must be rolling that way within the next second. */
    private static void roll(Minecraft mc, int t, int at, int key, int bit, String way) {
        var alt = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_ALT);
        var direction = InputConstants.Type.KEYSYM.getOrCreate(key);
        if (t == at) { rolled = 0; KeyMapping.set(alt, true); }
        if (t == at + 2) KeyMapping.set(direction, true);
        if (t == at + 3) KeyMapping.set(direction, false);
        if (t == at + 5) KeyMapping.set(alt, false);
        if (t > at + 2 && t < at + 20) server(mc, p -> {
            if (FlightSkillService.isRolling(p)) rolled |= FlightSkillService.isFlipping(p) ? 4 : FlightSkillService.rollDirection(p) < 0 ? 1 : 2;
        });
        if (t == at + 22) PreviewQuiet.check(TAG, rolled == bit, "an empath's copied Flight rolls on the real keys: " + way + " (" + rolled + ")");
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println(TAG + " CAPTURE " + pending + " spray " + spray(mc));
        } catch (Exception ex) {
            PreviewQuiet.report(TAG + " FAIL could not save " + pending + ": " + ex);
        }
        pending = null;
    }
}
