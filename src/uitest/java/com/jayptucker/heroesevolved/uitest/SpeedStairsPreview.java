package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.StairBlock;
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
 * A speedster sprinting up a staircase for real (the client holds forward and sprint), at a walking-pace Accelerate, a
 * middling one, flat out and in Redline, up stairs blocks and up a staircase of full blocks (flag
 * {@code heroes.preview.speed.stairs}). Every tick of each run is logged on both sides, and each run is checked: it
 * reaches the top, never goes back down, never passes through the staircase, and a side photograph is taken mid-climb.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SpeedStairsPreview {
    private record Run(String name, int level, boolean blocks, boolean redline) {}

    private static final Run[] RUNS = {
            new Run("stairs-slow", 0, false, false),
            new Run("stairs-mid", 2, false, false),
            new Run("stairs-fast", 5, false, false),
            new Run("stairs-redline", 5, false, true),
            new Run("blocks-slow", 0, true, false),
            new Run("blocks-mid", 2, true, false),
            new Run("blocks-fast", 5, true, false)};
    /** The ground the flat world stands on, where the run-up starts, the foot of the stairs, how many steps, each run's lane. */
    private static final int GROUND = -60, START_X = 300, FOOT_X = 312, STEPS = 20, LANE = 40;
    private static final int RUN_TICKS = 120, SPRINT_FROM = 20, SPRINT_TICKS = 70;

    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;
    private static int photos;
    /** The run under way (client side), and what it saw. */
    private static int run = -1;
    private static double highest, lowestAfterClimb, lastX, lastY;
    private static int backwards, collided, drops;
    private static boolean climbing;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.speed.stairs"); }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static int lane(int i) { return i * LANE; }

    private static void build(ServerPlayer p) {
        var level = p.serverLevel();
        for (int i = 0; i < RUNS.length; i++) {
            int z = lane(i);
            for (int dz = -1; dz <= 1; dz++) {
                for (int s = 0; s < STEPS; s++) {
                    int x = FOOT_X + s, top = GROUND + s;
                    for (int y = GROUND; y < top; y++) level.setBlockAndUpdate(new BlockPos(x, y, z + dz), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(new BlockPos(x, top, z + dz), RUNS[i].blocks ? Blocks.STONE_BRICKS.defaultBlockState()
                            : Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                }
                // A long landing at the top, so a fast run carries on along it instead of falling off.
                for (int x = FOOT_X + STEPS; x < FOOT_X + STEPS + 90; x++)
                    for (int y = GROUND; y < GROUND + STEPS; y++) level.setBlockAndUpdate(new BlockPos(x, y, z + dz), Blocks.STONE.defaultBlockState());
            }
        }
    }

    private static void sprint(Minecraft mc, boolean on) {
        mc.options.keyUp.setDown(on);
        mc.options.keySprint.setDown(on);
        if (mc.player != null) mc.player.setSprinting(on);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Stairs-" + System.currentTimeMillis(),
                    new LevelSettings("Stairs preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        worldTicks++;
        if (worldTicks == 150) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServer(mc, p -> {
                p.serverLevel().setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.SUPERSPEED_ID));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                build(p);
            });
        }
        int since = worldTicks - 200;
        if (since < 0) return;
        int i = since / RUN_TICKS, t = since % RUN_TICKS;
        if (i >= RUNS.length) {
            if (t == 0 && i == RUNS.length) {
                TempestCamera.fix(null, null);
                PreviewQuiet.check("STAIRS", photos == RUNS.length * 2, "every photograph taken (" + photos + ")");
                PreviewQuiet.quit();
            }
            return;
        }
        Run r = RUNS[i];
        int z = lane(i);
        switch (t) {
            case 0 -> {
                run = i;
                onServer(mc, p -> {
                    SpeedService.stop(p);
                    PlayerProgressionService.setLevel(p, r.level);
                    p.teleportTo(p.serverLevel(), START_X + .5, GROUND, z + .5, -90, 0);
                    p.setDeltaMovement(Vec3.ZERO);
                    PlayerEnergyService.restore(p, 999);
                });
            }
            case 8 -> onServer(mc, p -> { SpeedService.toggle(p); if (r.redline) SpeedService.redline(p); });
            case 12 -> {
                mc.player.setYRot(-90);
                mc.player.setXRot(0);
                highest = lastY = mc.player.getY();
                lastX = mc.player.getX();
                lowestAfterClimb = Double.MAX_VALUE;
                backwards = collided = drops = 0;
                climbing = false;
                TempestCamera.fix(new Vec3(FOOT_X + 8, GROUND + 9, z - 16), new Vec3(FOOT_X + 8, GROUND + 7, z));
            }
            default -> { }
        }
        if (t == SPRINT_FROM) sprint(mc, true);
        if (t > SPRINT_FROM && t <= SPRINT_FROM + SPRINT_TICKS) {
            var pl = mc.player;
            double x = pl.getX(), y = pl.getY();
            System.out.printf("STAIRS_C %s t=%d x=%.2f y=%.2f dx=%.2f dy=%.2f ground=%s hcol=%s sprint=%s%n", r.name, t - SPRINT_FROM,
                    x, y, x - lastX, y - lastY, pl.onGround(), pl.horizontalCollision, pl.isSprinting());
            if (x < lastX - .05) backwards++;
            if (pl.horizontalCollision) collided++;
            if (x > FOOT_X && y < lastY - .6 && x < FOOT_X + STEPS) drops++;
            // Inside the staircase: below the step under the runner's feet while over it.
            double under = GROUND + Math.min(STEPS, Math.max(0, Math.floor(x) - FOOT_X + 1));
            if (x > FOOT_X + .3 && x < FOOT_X + STEPS - .3 && y < under - 1.05) climbing = true;
            highest = Math.max(highest, y);
            lastX = x; lastY = y;
        }
        if (t == SPRINT_FROM + 10 || t == SPRINT_FROM + 22) {
            pending = "stairs-" + r.name + "-" + (t == SPRINT_FROM + 10 ? "a" : "b") + ".png";
        }
        if (t == SPRINT_FROM + SPRINT_TICKS + 1) {
            sprint(mc, false);
            double top = GROUND + STEPS;
            String what = String.format("highest=%.2f top=%.0f x=%.2f backwards=%d collided=%d drops=%d sunk=%s", highest, top,
                    mc.player.getX(), backwards, collided, drops, climbing);
            PreviewQuiet.report("STAIRS " + r.name + " " + what);
            PreviewQuiet.check("STAIRS", highest >= top - .05 && mc.player.getX() > FOOT_X + STEPS, r.name + " reaches the top");
            PreviewQuiet.check("STAIRS", !climbing, r.name + " never sinks into the staircase");
            PreviewQuiet.check("STAIRS", drops == 0, r.name + " never drops back down a step");
        }
    }

    /** The server's view of the same run, to catch corrections (a teleport through the steps) the client never shows. */
    @SubscribeEvent public static void server(ServerTickEvent.Post e) {
        if (!on() || run < 0) return;
        var players = e.getServer().getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        ServerPlayer p = players.getFirst();
        if (p.getX() > START_X && p.getX() < FOOT_X + STEPS + 80)
            System.out.printf("STAIRS_S %s x=%.2f y=%.2f momentum=%d%n", RUNS[run].name, p.getX(), p.getY(), SpeedService.momentum(p));
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("STAIRS_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("STAIRS FAIL screenshot " + ex); }
        pending = null;
    }
}
