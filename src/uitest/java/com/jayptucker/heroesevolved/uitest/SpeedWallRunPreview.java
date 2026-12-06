package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.SpeedWallRun;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * A speedster running up walls for real (the client holds Forward and Sprint and the wall run is its own,
 * client/SpeedWallRun), flag {@code heroes.preview.speed.wallrun}: up a six-block wall and over the top, seen from the
 * side, from behind and in first person; up a wall too tall to top, backflipping off; and a run too slow to climb at
 * all. Every tick is logged on both sides; each run is checked (the climb started or didn't, it topped the wall or
 * kicked off it, the server agreed and never pulled the body back), and the photographs are taken on the climb's own
 * moments, not on fixed ticks.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SpeedWallRunPreview {
    private enum Kind { VAULT, FLIP, SLOW }
    private enum View { SIDE, BEHIND, FIRST, THREE_QUARTER }
    private record Run(String name, int level, int height, int thick, Kind kind, View view) {}

    /** {@code tier} is the progression tier: Accelerate starts at the fastest run-speed setting it opens, tier + 1 (and
     *  never below 2: tier 0 is Power Level 1). Measured: setting 2 runs 1.1 blocks a tick and reaches the 1.25 a climb
     *  needs past 25 Momentum, setting 3 runs 1.4 to 1.5, setting 6 2.2. The slow run scrolls down to setting 1. */
    private static final Run[] RUNS = {
            new Run("vault", 5, 6, 30, Kind.VAULT, View.SIDE),
            new Run("behind", 5, 6, 30, Kind.VAULT, View.BEHIND),
            new Run("first", 2, 40, 3, Kind.FLIP, View.FIRST),
            new Run("flip", 2, 40, 3, Kind.FLIP, View.THREE_QUARTER),
            new Run("flip-side", 2, 40, 3, Kind.FLIP, View.SIDE),
            new Run("slow", 1, 6, 4, Kind.SLOW, View.SIDE)};
    /** The ground the flat world stands on, where the run-up starts, the wall's face, each run's lane. */
    private static final int GROUND = -60, START_X = 300, WALL_X = 316, LANE = 40;
    private static final int RUN_TICKS = 150, SPRINT_FROM = 20, SPRINT_TICKS = 80;

    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;
    private static int photos;
    /** vault: climb, over, landed; behind: the climb; first: climb twice, kick, round, over; flip and flip-side: climb,
     *  kick, round, over; slow: stopped. */
    private static final int expected = 3 + 1 + 5 + 4 + 4 + 1;
    /** The run under way (client side) and what it saw. */
    private static int run = -1;
    private static double highest, lastY;
    private static int climbTicks, endedAt, landedAt;
    private static boolean climbed, wasClimbing;
    private static boolean shotA;
    private static int climbShot = -1;
    /** What the server saw of the same run. */
    private static volatile boolean serverOnWall;
    private static volatile double serverHighest, serverLowestBack;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.speed.wallrun"); }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static int lane(int i) { return i * LANE; }

    private static void build(ServerPlayer p) {
        var level = p.serverLevel();
        for (int i = 0; i < RUNS.length; i++) {
            Run r = RUNS[i];
            int z = lane(i);
            BlockState face = r.kind == Kind.FLIP ? Blocks.POLISHED_ANDESITE.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
            for (int dz = -4; dz <= 4; dz++)
                for (int x = WALL_X; x < WALL_X + r.thick; x++)
                    for (int y = GROUND; y < GROUND + r.height; y++) level.setBlockAndUpdate(new BlockPos(x, y, z + dz), face);
            // A plain path to run up on, so the run-up reads.
            for (int x = START_X - 2; x < WALL_X; x++)
                for (int dz = -1; dz <= 1; dz++) level.setBlockAndUpdate(new BlockPos(x, GROUND - 1, z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
        }
    }

    private static void run(Minecraft mc, boolean on) {
        mc.options.keyUp.setDown(on);
        mc.options.keySprint.setDown(on);
        if (mc.player != null) mc.player.setSprinting(on);
    }

    /** Before the run: third person (so the body is drawn) or first, and a wide view of the wall until the first shot. */
    private static void camera(Minecraft mc, Run r, int z) {
        if (r.view == View.FIRST) {
            TempestCamera.fix(null, null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            return;
        }
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(new Vec3(WALL_X - 6, GROUND + 4, z - 14), new Vec3(WALL_X - 2, GROUND + 3, z));
    }

    /** Puts the camera on the body where it is now, from this run's side, so every shot is close whatever the height. */
    private static void follow(Run r, Vec3 body) {
        switch (r.view) {
            // In profile, along the face: the lean out from the wall and the feet on it read here.
            case SIDE -> TempestCamera.fix(body.add(-1.6, .9, -6.5), body.add(-.5, .9, 0));
            case BEHIND -> TempestCamera.fix(body.add(-5.5, 1.6, -2.4), body.add(.3, 1, 0));
            case THREE_QUARTER -> TempestCamera.fix(body.add(-5, 2.4, -4.6), body.add(-.3, .8, 0));
            case FIRST -> { }
        }
    }

    private static void shoot(Run r, Vec3 body, String name) {
        follow(r, body);
        pending = "wallrun-" + name + ".png";
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("WallRun-" + System.currentTimeMillis(),
                    new LevelSettings("Wall run preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        worldTicks++;
        // Only the body and the wall in the photographs: no toasts or tutorial (the HUD's layers are cancelled below;
        // hiding the GUI would hide the first-person hands too).
        if (worldTicks % 10 == 0) mc.getToasts().clear();
        if (worldTicks == 150) {
            onServer(mc, p -> {
                p.serverLevel().setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.SUPERSPEED_ID));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                build(p);
            });
        }
        int since = worldTicks - 220;
        if (since < 0) return;
        int i = since / RUN_TICKS, t = since % RUN_TICKS;
        if (i >= RUNS.length) {
            if (t == 0 && i == RUNS.length) {
                TempestCamera.fix(null, null);
                PreviewQuiet.check("WALLRUN", photos == expected, "every photograph taken (" + photos + " of " + expected + ")");
                PreviewQuiet.quit();
            }
            return;
        }
        Run r = RUNS[i];
        int z = lane(i);
        var pl = mc.player;
        switch (t) {
            case 0 -> {
                run(mc, false);
                mc.options.keyJump.setDown(false);
                onServer(mc, p -> {
                    SpeedService.stop(p);
                    PlayerProgressionService.setLevel(p, r.level);
                    p.teleportTo(p.serverLevel(), START_X + .5, GROUND, z + .5, -90, 0);
                    p.setDeltaMovement(Vec3.ZERO);
                    PlayerEnergyService.restore(p, 999);
                    p.resetFallDistance();
                });
            }
            case 8 -> onServer(mc, SpeedService::toggle);
            case 12 -> {
                run = i;
                pl.setYRot(-90);
                // In first person the runner looks up the wall they climb (as anyone climbing a thin one must).
                pl.setXRot(r.view == View.FIRST ? -35 : 0);
                highest = lastY = pl.getY();
                climbTicks = 0; endedAt = landedAt = -1;
                climbed = wasClimbing = shotA = false;
                climbShot = -1;
                serverOnWall = false; serverHighest = GROUND; serverLowestBack = 0;
                camera(mc, r, z);
            }
            default -> { }
        }
        if (t == SPRINT_FROM) run(mc, true);
        // Down to the slowest setting, as a scroll would (only while sprinting with Accelerate on).
        if (r.kind == Kind.SLOW && (t == SPRINT_FROM + 2 || t == SPRINT_FROM + 3))
            onServer(mc, p -> SpeedService.changeSpeed(p, -1));
        if (t <= SPRINT_FROM || t > SPRINT_FROM + SPRINT_TICKS) {
            if (t == SPRINT_FROM + SPRINT_TICKS + 1) finish(mc, r);
            return;
        }
        int s = t - SPRINT_FROM;
        double y = pl.getY();
        boolean climbing = SpeedWallRun.climbing() != null;
        System.out.printf("WALLRUN_C %s t=%d x=%.2f y=%.2f dx=%.3f dy=%.3f ground=%s hcol=%s sprint=%s wall=%s%n", r.name, s,
                pl.getX(), y, pl.getDeltaMovement().x, y - lastY, pl.onGround(), pl.horizontalCollision, pl.isSprinting(), climbing);
        if (climbing) { climbed = true; climbTicks++; }
        if (wasClimbing && !climbing) endedAt = s;
        wasClimbing = climbing;
        highest = Math.max(highest, y);
        lastY = y;
        if (endedAt >= 0 && landedAt < 0 && pl.onGround()) landedAt = s;
        // Photographs on the climb's own moments, the camera placed on the body each time.
        Vec3 body = pl.position();
        switch (r.kind) {
            case VAULT -> {
                if (!shotA && climbing && y >= GROUND + 2.6) { shotA = true; climbShot = s; shoot(r, body, r.name + "-a-climb"); }
                if (r.view == View.SIDE && endedAt >= 0 && s == endedAt + 2) shoot(r, body, r.name + "-b-over");
                if (r.view == View.SIDE && landedAt >= 0 && s == landedAt + 2) shoot(r, body, r.name + "-c-landed");
            }
            case FLIP -> {
                if (!shotA && climbing && y >= GROUND + 6) { shotA = true; climbShot = s; shoot(r, body, r.name + "-a-climb"); }
                // First person: two ticks on too, the other fist up.
                if (r.view == View.FIRST && climbShot >= 0 && s == climbShot + 2) shoot(r, body, r.name + "-a2-climb");
                if (endedAt >= 0 && s == endedAt + 2) shoot(r, body, r.name + "-b-kick");
                if (endedAt >= 0 && s == endedAt + 5) shoot(r, body, r.name + "-c-round");
                if (endedAt >= 0 && s == endedAt + 8) shoot(r, body, r.name + "-d-over");
            }
            case SLOW -> { if (s == 30) shoot(r, body, r.name + "-a-stopped"); }
        }
        // Let go once the run has done what it came for, so a landed vault doesn't run off the far side.
        if (r.kind == Kind.VAULT && landedAt >= 0) run(mc, false);
        if (r.kind == Kind.FLIP && endedAt >= 0) run(mc, false);
    }

    private static void finish(Minecraft mc, Run r) {
        run(mc, false);
        var pl = mc.player;
        String what = String.format("climbed=%s ticks=%d highest=%.2f (%.2f up) server=%.2f serverOnWall=%s pulledBack=%.2f end=(%.2f, %.2f) ground=%s",
                climbed, climbTicks, highest, highest - GROUND, serverHighest, serverOnWall, serverLowestBack, pl.getX(), pl.getY(), pl.onGround());
        PreviewQuiet.report("WALLRUN " + r.name + " " + what);
        switch (r.kind) {
            case VAULT -> {
                PreviewQuiet.check("WALLRUN", climbed && serverOnWall, r.name + ": the run goes up the wall, and the server agrees");
                PreviewQuiet.check("WALLRUN", pl.getX() > WALL_X + .3 && Math.abs(pl.getY() - (GROUND + r.height)) < .01 && pl.onGround(),
                        r.name + ": over the lip and standing on top");
                PreviewQuiet.check("WALLRUN", serverHighest >= GROUND + r.height - .01, r.name + ": the server saw it reach the top too");
            }
            case FLIP -> {
                PreviewQuiet.check("WALLRUN", climbed && serverOnWall, r.name + ": the run goes up the wall, and the server agrees");
                PreviewQuiet.check("WALLRUN", highest - GROUND > 8 && highest - GROUND < r.height - 2, r.name + ": as high as the pace carries it, short of the top");
                PreviewQuiet.check("WALLRUN", pl.getX() < WALL_X && pl.onGround() && Math.abs(pl.getY() - GROUND) < .01,
                        r.name + ": kicked off it and back on the ground in front of it");
            }
            case SLOW -> {
                PreviewQuiet.check("WALLRUN", !climbed && !serverOnWall && highest < GROUND + 1.3, r.name + ": too slow to climb: the wall stops the run");
            }
        }
        PreviewQuiet.check("WALLRUN", serverLowestBack < .6, r.name + ": the server never pulled the body back (" + serverLowestBack + ")");
        run = -1;
    }

    /** The server's view of the same run, to catch corrections (the body pulled back down the wall) the client hides. */
    @SubscribeEvent public static void server(ServerTickEvent.Post e) {
        if (!on() || run < 0) return;
        var players = e.getServer().getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        ServerPlayer p = players.getFirst();
        if (p.getX() < START_X - 1) return;
        boolean wall = SpeedService.onWall(p);
        if (wall) serverOnWall = true;
        // How far below its best the body fell while still on the wall: a correction would show as a drop mid-climb.
        if (wall) serverLowestBack = Math.max(serverLowestBack, serverHighest - p.getY());
        serverHighest = Math.max(serverHighest, p.getY());
        System.out.printf("WALLRUN_S %s x=%.2f y=%.2f onWall=%s momentum=%d sprint=%s%n", RUNS[run].name, p.getX(), p.getY(), wall,
                SpeedService.momentum(p), p.isSprinting());
    }

    @SubscribeEvent public static void hud(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) {
        if (on() && run >= 0) e.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("WALLRUN_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("WALLRUN FAIL screenshot " + ex); }
        pending = null;
    }

}
