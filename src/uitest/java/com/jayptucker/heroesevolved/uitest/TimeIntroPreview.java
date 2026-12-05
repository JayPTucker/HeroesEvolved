package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.VisionReachPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import com.jayptucker.heroesevolved.time.intro.SkyFight;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService.Beat;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService.Phase;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

import java.nio.file.*;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Plays the whole Space-Time vision as a player would and photographs it beat by beat: the held moment (from up the
 * avenue, nearer and blurring, at Sylar's elbow with the prompt), the grab and the spin, Ted's side, Peter sent off, Ted's
 * plea, the burning reach, the wave, time stopped and run back with everyone's ghosts, the beginning, the push, home.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TimeIntroPreview {
    private static boolean started, granted, home;
    private static int ticks, worldTicks, step, homeTicks, stepAt = -1;
    private static String pending, shot;
    private static int shotAt = -1;
    /** Give up if the scene stalls on a beat that never comes. */
    private static final int LIMIT = 20 * 60 * 8;

    /** A beat: once {@code ready} holds, wait {@code delay} ticks, do {@code act}, then photograph {@code shot}. */
    private record Step(BooleanSupplier ready, int delay, Consumer<Minecraft> act, String shot) {}

    private static boolean phase(Phase p) { return TimeIntroService.phase() == p; }
    private static boolean beat(Beat b) { return TimeIntroService.phase() == Phase.TED && TimeIntroService.beat() == b; }
    private static final BooleanSupplier NEXT = () -> true;

    private static Step at(BooleanSupplier ready, int delay, String shot) { return new Step(ready, delay, null, shot); }
    private static Step act(BooleanSupplier ready, int delay, Consumer<Minecraft> act, String shot) { return new Step(ready, delay, act, shot); }

    /** Stands the player at {@code feet}, looking at {@code target}, and sets the camera. */
    private static Consumer<Minecraft> stand(Vec3 feet, Vec3 target, CameraType camera) {
        return mc -> {
            Vec3 look = target.subtract(feet.add(0, 1.62, 0));
            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
            onServer(mc, p -> p.teleportTo(p.serverLevel(), feet.x, feet.y, feet.z, yaw, pitch));
            mc.options.setCameraType(camera);
        };
    }

    private static Consumer<Minecraft> camera(CameraType camera) { return mc -> mc.options.setCameraType(camera); }
    private static Consumer<Minecraft> server(Consumer<ServerPlayer> action) { return mc -> onServer(mc, action); }

    private static Vec3 sylarChest() { return VisionGeometry.sylar().add(0, 1.3, 0); }
    private static Vec3 street(double x, double z) { return new Vec3(x, CityGrid.STREET_Y, z); }
    private static final Vec3 TED = IntroBlast.CENTER.add(0, 1.3, 0);
    /** Where the player waits by the plaza: north of Ted, inside his reach and outside his heat. */
    private static final Vec3 BY_TED = street(IntroBlast.CENTER.x - 0.6, IntroBlast.CENTER.z - 5);

    private static final List<Step> STEPS = List.of(
            // Act one: the Last Day's ending, held the instant Sylar appears.
            act(() -> phase(Phase.SWORD), 50, stand(VisionGeometry.swordArrival(), sylarChest(), CameraType.FIRST_PERSON), null),
            at(NEXT, 6, "1-held-moment"),
            act(NEXT, 6, mc -> stand(street(VisionGeometry.sylar().x + 0.6, VisionGeometry.sylar().z + 7), sylarChest(), CameraType.FIRST_PERSON).accept(mc), null),
            at(NEXT, 8, "1b-nearer-it-swims"),
            act(NEXT, 6, stand(street(VisionGeometry.swordHand().x + 0.3, VisionGeometry.swordHand().z + 1.6), VisionGeometry.swordHand(), CameraType.FIRST_PERSON), null),
            at(NEXT, 8, "1c-grab-the-sword"),
            act(NEXT, 4, camera(CameraType.THIRD_PERSON_BACK), "1d-sylar-glints"),
            act(NEXT, 6, mc -> { mc.options.setCameraType(CameraType.FIRST_PERSON); onServer(mc, p -> TimeIntroService.reach(p, VisionReachPayload.SWORD)); }, null),
            at(() -> phase(Phase.GRAB), 16, "2-hands-on-the-sword"),
            at(() -> phase(Phase.GRAB), 18, "2b-time-spins-back"),
            // Act two: thrown back to Ted's side, minutes before the light.
            at(() -> phase(Phase.TED), 8, "3-thrown-back"),
            act(NEXT, 34, mc -> onServer(mc, p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0, -24)), null),
            at(NEXT, 6, "3b-teds-side-fight-overhead"),
            act(NEXT, 2, mc -> { stand(BY_TED, TED, CameraType.FIRST_PERSON).accept(mc); TimeIntroService.skipTo(SkyFight.VISION.landAt() + 2); }, null),
            at(() -> beat(Beat.PETER), 14, "4-peter-get-back"),
            act(NEXT, 2, server(Dialogue::advance), null),
            at(NEXT, 40, "4b-who-are-you"),
            act(NEXT, 2, server(p -> Dialogue.choose(p, 0)), null),
            at(NEXT, 40, "4c-what-guy"),
            act(NEXT, 2, server(p -> Dialogue.choose(p, 0)), null),
            at(NEXT, 40, "4d-keep-him-talking"),
            act(NEXT, 2, server(Dialogue::finish), null),
            act(() -> beat(Beat.PETER_GOES), 10, stand(BY_TED, TED.add(0, 3, 6), CameraType.FIRST_PERSON), null),
            at(NEXT, 4, "4e-peter-flies-off"),
            act(() -> beat(Beat.TED), 2, stand(BY_TED, TED, CameraType.FIRST_PERSON), null),
            at(NEXT, 40, "5-got-to-be-a-way"),
            act(NEXT, 2, server(Dialogue::advance), null),
            at(NEXT, 50, "5b-cant-hold-it"),
            act(NEXT, 2, server(Dialogue::advance), null),
            at(NEXT, 60, "5c-abilities"),
            act(NEXT, 2, server(p -> Dialogue.choose(p, 0)), null),
            at(NEXT, 50, "5d-teleport-me"),
            act(NEXT, 2, server(Dialogue::finish), null),
            act(() -> beat(Beat.REACH), 4, stand(BY_TED, TED, CameraType.FIRST_PERSON), null),
            at(NEXT, 8, "5e-reach-for-ted"),
            act(NEXT, 2, server(p -> TimeIntroService.reach(p, VisionReachPayload.TED)), null),
            at(() -> beat(Beat.BURN), 14, "6-hand-burns"),
            at(() -> beat(Beat.BURN), 14, "6b-thrown-back"),
            act(() -> beat(Beat.LAST), 4, stand(BY_TED.add(0, 0, -1.5), TED, CameraType.FIRST_PERSON), null),
            at(NEXT, 30, "6c-its-no-use"),
            at(NEXT, 100, "6d-find-hiro"),
            at(() -> beat(Beat.WAVE), 8, "7-the-wave"),
            at(() -> beat(Beat.BLAST), 2, "7b-the-light"),
            // Time stops, and everything runs back: the crowd, Peter, Sylar, Ted, and the visitors' own ghosts.
            at(() -> phase(Phase.STOPPED), 4, "8-time-stops"),
            act(NEXT, 20, camera(CameraType.THIRD_PERSON_BACK), "8b-held-behind"),
            act(NEXT, IntroBlast.FREEZE_TICKS - 10, camera(CameraType.THIRD_PERSON_FRONT), "8c-running-back"),
            // Where the player stood by Ted: their ghost walks back through it.
            act(NEXT, 12, mc -> TempestCamera.fix(BY_TED.add(5, 2.6, -4), BY_TED.add(0, 1.1, 0)), null),
            at(NEXT, 4, "8d-ghosts-walk-back"),
            act(NEXT, 2, mc -> TempestCamera.fix(null, null), null),
            act(NEXT, 20, camera(CameraType.FIRST_PERSON), "8e-running-back-ahead"),
            at(NEXT, 40, "8f-nearly-back"),
            // The beginning: Sylar with his hand on Ted's shoulder.
            at(() -> phase(Phase.BEGINNING), 12, "9-before-any-of-it"),
            act(NEXT, 2, mc -> TempestCamera.fix(IntroBlast.CENTER.add(4.5, 2.4, -3.5), IntroBlast.CENTER.add(0.4, 1.4, 0)), null),
            at(NEXT, 4, "9b-sylars-hand-on-ted"),
            act(NEXT, 2, mc -> TempestCamera.fix(null, null), null),
            act(NEXT, 2, mc -> {
                StoryActorEntity sylar = TimeIntroService.actor(StoryActorEntity.Role.SYLAR);
                if (sylar != null) stand(street(sylar.getX(), sylar.getZ() - 8), sylar.position().add(0, 1.4, 0), CameraType.FIRST_PERSON).accept(mc);
            }, null),
            act(() -> phase(Phase.PUSH), 8, camera(CameraType.THIRD_PERSON_FRONT), "9c-thrown-off"));

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (p != null) action.accept(p);
        });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.timeintro")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.hideGui = false; // the prompt, the captions and the instruction line are part of what is checked
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(12);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Intro-" + System.currentTimeMillis(),
                    new LevelSettings("Intro preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(5L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        var server = mc.getSingleplayerServer();
        worldTicks++;
        // A new world starts players on the Last Day; this preview is about the vision, so wake straight in the bunker.
        if (worldTicks == 5) onServer(mc, p -> com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p));
        var city = server.getLevel(TimeIntroService.DIMENSION);
        // After the stasis awakening has let the player go and the city stands, the power wakes.
        if (!granted && worldTicks > 240 && city != null && FractureCity.get(city).ready()) {
            granted = true;
            System.out.println("INTRO_GRANT at " + worldTicks);
            onServer(mc, p -> PlayerAbilityService.grantAbility(p, ModAbilities.TIME_MANIPULATION_ID));
        }
        if (!granted) return;
        if (worldTicks > LIMIT) {
            PreviewQuiet.report("FAIL vision preview stalled at step " + step + " (phase " + TimeIntroService.phase() + ", beat "
                    + TimeIntroService.beat() + ")");
            PreviewQuiet.quit();
            return;
        }
        if (shot != null) {
            if (worldTicks >= shotAt) { pending = shot; shot = null; }
            return;
        }
        if (!TimeIntroService.sceneRunning() && step > 0) {
            if (!home) { home = true; homeTicks = 0; mc.options.setCameraType(CameraType.FIRST_PERSON); System.out.println("INTRO_HOME"); }
            if (step < STEPS.size()) PreviewQuiet.report("FAIL vision ended before step " + step + " of " + STEPS.size());
            if (++homeTicks == 30) pending = "vision-10-home.png";
            if (homeTicks > 50) PreviewQuiet.quit();
            step = STEPS.size();
            return;
        }
        if (step >= STEPS.size()) return;
        Step s = STEPS.get(step);
        if (stepAt < 0) {
            if (!s.ready().getAsBoolean()) return;
            stepAt = worldTicks;
        }
        if (worldTicks - stepAt < s.delay()) return;
        if (s.act() != null) s.act().accept(mc);
        if (s.shot() != null) { shotAt = worldTicks + 3; shot = "vision-" + s.shot() + ".png"; }
        step++;
        stepAt = -1;
        System.out.println("VISION_STEP " + step + " phase " + TimeIntroService.phase() + " beat " + TimeIntroService.beat());
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent()); image.writeToFile(out);
            System.out.println("INTRO_CAPTURE " + pending + " fps=" + mc.getFps());
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
