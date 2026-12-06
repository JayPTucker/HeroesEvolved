package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.FlightDynamicsService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSpeedControl;
import com.jayptucker.heroesevolved.flight.SoundBarrier;
import com.jayptucker.heroesevolved.network.FlightSpeedInputPayload;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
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
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Flight at speed (December 2026): breaking the sound barrier once as the flyer speeds up, the top cruise with its vapour
 * cone and contrails, the real scroll packets spun up and down at the top (which used to boom over and over), a hard
 * turn, first person, a Skyburst at ten blocks a tick, and a slow cruise. Photographed from a camera that rides beside
 * the flyer. Run with {@code ./gradlew runClient --init-script tools/flight-speed-preview.init.gradle}; photographs land
 * in {@code build/flight-speed-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FlightSpeedPreview {
    private static final String TAG = "FLIGHT_SPEED_PREVIEW";
    /** The staging area: a strip of force-loaded flat ground east of here, well away from spawn. */
    private static final int X = 200, Z = 200;
    private static boolean started;
    private static int startup, age;
    private static String pending;
    /** The camera riding beside the flyer: where it sits and what it looks at, both from the flyer's drawn feet. */
    private static Vec3 seat, aim;
    private static volatile int booms = -1;
    private static volatile double serverSpeed;
    private static int boomAt = -1, burstAt = -1;

    private static final int START = 330;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.flightspeed"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard(TAG, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static ServerLevel world(ServerPlayer p) { return p.getServer().overworld(); }

    private static void stage(ServerPlayer p) {
        var world = world(p);
        for (int cx = (X - 16) >> 4; cx <= (X + 240) >> 4; cx++)
            for (int cz = (Z - 48) >> 4; cz <= (Z + 48) >> 4; cz++)
                world.setChunkForced(cx, cz, true);
        p.teleportTo(world, X + .5, -60, Z + .5, -90, 0);
        System.out.println(TAG + " staged in " + p.level().dimension().location() + " at " + p.blockPosition()
                + " on " + world.getBlockState(p.blockPosition().below()));
    }

    /** A flyer in the air at {@code (x, y, z)} facing east, flight on, at the wheel step asked for. */
    private static void fly(ServerPlayer p, double x, double y, double z, int step, boolean forward) {
        FlightDynamicsService.forget(p);
        FlightService.stopForPowerRemoval(p);
        SoundBarrier.forget(p);
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 999);
        p.removeAllEffects();
        p.teleportTo(world(p), x, y, z, -90, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        // Still "on the ground" from where it stood until its next move, and the wheel only turns in the air.
        p.setOnGround(false);
        FlightService.toggleFlight(p);
        FlightService.setForwardInput(p, forward);
        for (int i = 0; i < step; i++) FlightService.changeSpeed(p, 1);
    }

    /** Watches the barrier and the speed on the server, for the shots to be timed by and the checks. */
    private static void watch(Minecraft mc) {
        server(mc, p -> {
            booms = SoundBarrier.booms(p);
            serverSpeed = p.getDeltaMovement().length();
            PlayerEnergyService.restore(p, 999);
            if (age % 10 == 0 && serverSpeed > .5) {
                // How far ahead the world has loaded, against what the outrun cap asks for.
                var look = p.getLookAngle();
                StringBuilder loaded = new StringBuilder();
                for (int d : new int[] {16, 32, 48, 64, 84, 112, 144})
                    loaded.append(' ').append(d).append(p.serverLevel().hasChunkAt(
                            net.minecraft.util.Mth.floor(p.getX() + look.x * d), net.minecraft.util.Mth.floor(p.getZ() + look.z * d)) ? "+" : "-");
                var data = p.getData(ModDataAttachments.PLAYER_FLIGHT.get());
                System.out.println(String.format(java.util.Locale.ROOT,
                        "%s speed age=%d x=%.0f v=%.2f step=%d level=%d pose=%s forward=%s ground=%s wants=%.2f allowed=%.2f view=%d loaded%s",
                        TAG, age, p.getX(), serverSpeed, data.speedStep(), PlayerProgressionService.getLevel(p),
                        data.visualPoseActive(), data.movingForward(), p.onGround(),
                        FlightService.cruiseSpeed(p, data.speedStep(), look), FlightService.cruiseSpeed(p, 4, look),
                        p.server.getPlayerList().getViewDistance(), loaded));
            }
        });
    }

    private static void ride(Vec3 seatOffset, Vec3 aimOffset) {
        seat = seatOffset;
        aim = aimOffset;
    }

    @SubscribeEvent public static void camera(RenderFrameEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (!on() || seat == null || mc.player == null) return;
        Vec3 at = mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        TempestCamera.fix(at.add(seat), at.add(aim));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.fov().set(80);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("FlightSpeed-" + System.currentTimeMillis(),
                    new LevelSettings("Flight speed preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.FLIGHT_ID).unlock(ModAbilities.FLIGHT_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.FLIGHT_ID));
                PlayerProgressionService.setLevel(p, 5);
                PlayerPowerSyncService.sync(p);
                stage(p);
                world(p).setDayTime(4000);
            });
            return;
        }
        // Start once the cryo release's wake (about seven seconds of chat and tint) is over, so the shots are clean.
        if (age < START) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - START);
    }

    private static void script(Minecraft mc, int t) {
        watch(mc);
        // 1. Speeding up from a hover to the top step: the barrier breaks once. A camera rides beside, a little behind.
        if (t == 0) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.keyUp.setDown(true);
            ride(new Vec3(-9, 3, 15), new Vec3(-5, .9, 0));
            server(mc, p -> fly(p, X + .5, -36, Z + .5, 4, true));
        }
        if (t > 2 && t < 70 && boomAt < 0 && booms > 0) boomAt = t;
        if (boomAt > 0) {
            if (t == boomAt + 1) pending = "flight-speed-1-barrier-a.png";
            if (t == boomAt + 3) pending = "flight-speed-1-barrier-b.png";
            if (t == boomAt + 6) pending = "flight-speed-1-barrier-c.png";
            if (t == boomAt + 10) pending = "flight-speed-1-barrier-d.png";
        }
        if (t == 70) {
            PreviewQuiet.check(TAG, boomAt > 0 && booms == 1, "speeding up to the top breaks the barrier once (" + booms + ")");
            PreviewQuiet.check(TAG, serverSpeed > FlightSpeedControl.OUTRUN + .5,
                    String.format(java.util.Locale.ROOT, "the top cruise is past the old top speed: %.2f blocks a tick", serverSpeed));
            pending = "flight-speed-2-top-speed.png";
        }
        if (t == 74) {
            ride(new Vec3(2, 1.4, 6), new Vec3(-5, .9, 0));
            pending = "flight-speed-2-top-speed-close.png";
        }
        // 2. The wheel spun up and down at the top by the very packets the scroll sends: no more booms.
        if (t >= 80 && t < 140) {
            int direction = (t / 2) % 3 == 0 ? -1 : 1;
            PacketDistributor.sendToServer(new FlightSpeedInputPayload(direction));
            if (t % 4 == 0) PacketDistributor.sendToServer(new FlightSpeedInputPayload(1));
        }
        if (t == 100) { ride(new Vec3(-4, 2.2, 11), new Vec3(-3, .9, 0)); pending = "flight-speed-3-scrolling.png"; }
        if (t == 150) PreviewQuiet.check(TAG, booms == 1, "scrolling up and down at the top for three seconds booms no more (" + booms + ")");

        // 3. A hard turn at the top speed, watched from above the outside of the arc: the contrails stay joined.
        if (t == 160) {
            ride(new Vec3(-6, 14, 18), new Vec3(-2, .9, -4));
            server(mc, p -> fly(p, X + .5, -30, Z + 30.5, 4, true));
        }
        if (t >= 205 && t < 225) {
            float yaw = -90 - (t - 204) * 7;
            mc.player.setYRot(yaw);
            server(mc, p -> p.setYRot(yaw));
        }
        if (t == 212) pending = "flight-speed-4-turn-a.png";
        if (t == 220) pending = "flight-speed-4-turn-b.png";
        if (t == 232) pending = "flight-speed-4-turn-c.png";

        // 4. First person at the top speed: air streams past the edges of the view.
        if (t == 250) {
            seat = null;
            TempestCamera.fix(null, null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            server(mc, p -> fly(p, X + .5, -36, Z + .5, 4, true));
        }
        if (t == 300) pending = "flight-speed-5-first-person.png";
        if (t == 304) pending = "flight-speed-5-first-person-b.png";

        // 5. A Skyburst at full charge: ten blocks a tick, one boom, the contrails unbroken.
        if (t == 320) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.keyUp.setDown(false);
            ride(new Vec3(-10, 3, 16), new Vec3(-6, .9, 0));
            server(mc, p -> { fly(p, X + .5, -34, Z + .5, 0, false); FlightDynamicsService.addMomentum(p, 100); FlightDynamicsService.pressSkyburst(p); });
        }
        if (t == 352) { burstAt = t; server(mc, FlightDynamicsService::releaseSkyburst); }
        if (burstAt > 0) {
            if (t == burstAt + 3) pending = "flight-speed-6-skyburst-a.png";
            if (t == burstAt + 8) pending = "flight-speed-6-skyburst-b.png";
            if (t == burstAt + 15) pending = "flight-speed-6-skyburst-c.png";
            if (t == burstAt + 30) PreviewQuiet.check(TAG, booms == 1, "a Skyburst's release is its one boom (" + booms + ")");
        }

        // 6. The first cruise step: a gentle trail, no cone.
        if (t == 400) {
            mc.options.keyUp.setDown(true);
            ride(new Vec3(-3, 1.8, 8), new Vec3(-2, .9, 0));
            server(mc, p -> fly(p, X + .5, -40, Z + .5, 1, true));
        }
        if (t == 450) {
            PreviewQuiet.check(TAG, booms == 0, "the first cruise step stays under the barrier (" + booms + ")");
            pending = "flight-speed-7-slow-cruise.png";
        }

        // 7. Dusk, at the top speed.
        if (t == 470) {
            ride(new Vec3(-4, 2.2, 11), new Vec3(-3, .9, 0));
            server(mc, p -> { world(p).setDayTime(12900); fly(p, X + .5, -36, Z + .5, 4, true); });
        }
        if (t == 530) pending = "flight-speed-8-dusk.png";
        if (t == 545) {
            mc.options.keyUp.setDown(false);
            seat = null;
            TempestCamera.fix(null, null);
            PreviewQuiet.quit();
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println(TAG + " CAPTURE " + pending);
        } catch (Exception ex) {
            PreviewQuiet.report(TAG + " FAIL could not save " + pending + ": " + ex);
        }
        pending = null;
    }
}
