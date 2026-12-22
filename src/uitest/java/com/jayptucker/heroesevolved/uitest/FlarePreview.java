package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.flare.FlareData;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.flare.FlareLand;
import com.jayptucker.heroesevolved.flare.HeatFatigue;
import com.jayptucker.heroesevolved.flare.SolarFlare;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The solar flare through every phase (flare/SolarFlare), in a flat world 200 blocks from spawn: its sun and its front
 * from the storm's start to the hit (square without a shader pack, round under one that draws a round sun), then the
 * land a day after the hit (grass dead, dirt parching, fires in the open, open water boiling, some mobs lying down) and
 * at its worst (every mob down). Run it again after {@code tools/shaders.init.gradle} for the shader pack's look.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FlarePreview {
    static final long MORNING = 2000;
    /** The camera: where it stands for the sky and for the land. */
    static final double[] SKY = {200.5, -58, 200.5}, LAND = {200.5, -56.5, 200.5}, POND = {207.5, -57.2, 198.5},
            HERD_VIEW = {213.5, -57.5, 190.5};
    /** The scene east of the camera: its middle, and the pond in it. */
    static final BlockPos SCENE = new BlockPos(214, -61, 200);
    static final int POND_X0 = 210, POND_X1 = 214, POND_Z0 = 196, POND_Z1 = 200;

    /** One photograph: what the server does first, how long to wait, and where the camera looks. */
    record Shot(String name, Consumer<MinecraftServer> setup, int delay, double[] at, float yaw, float pitch, int fov) {}

    static final List<Shot> SHOTS = new ArrayList<>();

    static {
        sky("flare-01-storm-sun.png", .05F, 30);
        sky("flare-02-storm.png", .05F, 70);
        sky("flare-03-halfway.png", .5F, 70);
        sky("flare-04-last-day.png", FlareGeometry.CLOSE, 70);
        sky("flare-05-last-hours.png", .9F, 90);
        sky("flare-06-nearly-here.png", .97F, 100);
        // The hit: its flash fades over ten seconds, and the swollen white sun is left.
        SHOTS.add(new Shot("flare-07-hit-flash.png", s -> SolarFlare.jump(s, 1), 30, SKY, -90, -42, 70));
        SHOTS.add(new Shot("flare-08-hit.png", s -> {}, 220, SKY, -90, -42, 70));
        SHOTS.add(new Shot("flare-09-hit-sun.png", s -> {}, 20, SKY, -90, -42, 30));
        // A day after: the land, then the pond close up.
        SHOTS.add(new Shot("flare-10-a-day-after.png", s -> { SolarFlare.after(s, 1); timelapse(s.overworld(), 2, true); animals(s.overworld()); }, 60, LAND, -90, 12, 70));
        SHOTS.add(new Shot("flare-11-boiling.png", s -> {}, 40, POND, -100, 38, 70));
        // Its worst: every mob down.
        SHOTS.add(new Shot("flare-12-worst.png", s -> { SolarFlare.after(s, FlareGeometry.SWELTER_DAYS); timelapse(s.overworld(), 5, false); animals(s.overworld()); }, 60, LAND, -90, 12, 70));
        SHOTS.add(new Shot("flare-13-lying.png", s -> {}, 20, HERD_VIEW, -35, 16, 60));
    }

    static {
        // Only the sky, while its drawing is being worked on: -PskyOnly.
        if (Boolean.getBoolean("heroes.preview.flare.sky")) SHOTS.removeIf(s -> s.at() != SKY || s.name().compareTo("flare-07") > 0);
    }

    static void sky(String name, float progress, int fov) {
        SHOTS.add(new Shot(name, s -> SolarFlare.jump(s, progress), 60, SKY, -90, -42, fov));
    }

    static int ticks, world, shot = -1, shotAt, quitAt = -1;
    static boolean started;
    static String pending;
    static final List<Mob> HERD = new ArrayList<>();

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.flare")) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(3);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            // Fires stay where the flare lights them: spreading, they would burn the scene down between shots.
            rules.getRule(GameRules.RULE_DOFIRETICK).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Flare-" + System.currentTimeMillis(),
                    new LevelSettings("Flare preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),
                    mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        world++;
        var server = mc.getSingleplayerServer();
        if (world == 180) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.connection.teleport(SKY[0], SKY[1], SKY[2], -90, -42);
            ServerLevel level = server.overworld();
            level.setWeatherParameters(12000, 0, false, false);
            level.setDayTime(MORNING);
            // Peaceful keeps the animals; an older world's flare has no film.
            SolarFlare.clear(server);
            SolarFlare.begin(server, true);
        });
        if (world == 190) server.execute(() -> build(server.overworld()));
        if (world == 200) {
            mc.setScreen(null);
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.renderDistance().set(12);
            mc.gui.getChat().clearMessages(true);
            mc.getToasts().clear();
        }
        if (world < 220) return;
        if (quitAt >= 0) {
            if (world >= quitAt) PreviewQuiet.quit();
            return;
        }
        if (shot < 0 || shot < SHOTS.size() && world - shotAt >= SHOTS.get(shot).delay() + 12) {
            shot++;
            shotAt = world;
            if (shot >= SHOTS.size()) {
                // On the server's thread: it reads the land and the herd.
                if (!Boolean.getBoolean("heroes.preview.flare.sky")) server.execute(() -> judge(server));
                quitAt = world + 20;
                return;
            }
            Shot s = SHOTS.get(shot);
            server.execute(() -> {
                s.setup().accept(server);
                var p = server.getPlayerList().getPlayer(mc.player.getUUID());
                p.connection.teleport(s.at()[0], s.at()[1], s.at()[2], s.yaw(), s.pitch());
            });
            mc.options.fov().set(s.fov());
        }
        if (shot >= SHOTS.size()) return;
        Shot s = SHOTS.get(shot);
        float[] look = look(s, mc);
        mc.player.setYRot(look[0]);
        mc.player.setXRot(look[1]);
        mc.player.yRotO = look[0];
        mc.player.xRotO = look[1];
        if (world - shotAt == s.delay()) pending = s.name();
    }

    /**
     * Where a shot looks. A shader pack tilts the sun's path, which moves the sun off the sky shots' fixed aim, and the
     * wave, level at the sun, then reads tilted as a level line seen from the side does; so under a pack the sky shots
     * look straight at the sun, in the frame {@code FlareSkyRenderer} draws it in.
     */
    static float[] look(Shot s, Minecraft mc) {
        if (s.at() != SKY || !com.jayptucker.heroesevolved.client.effects.EffectShaders.pack() || mc.level == null) return new float[] {s.yaw(), s.pitch()};
        org.joml.Quaternionf q = com.mojang.math.Axis.YP.rotationDegrees(-90.0F)
                .mul(com.mojang.math.Axis.ZP.rotationDegrees(com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation()))
                .mul(com.mojang.math.Axis.XP.rotationDegrees(mc.level.getTimeOfDay(1) * 360.0F));
        org.joml.Vector3f d = q.transform(new org.joml.Vector3f(0, 1, 0));
        return new float[] {(float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.asin(d.y))};
    }

    /** The scene: a pond, grass and flowers, a tree and a wooden hut, east of the camera. */
    static void build(ServerLevel level) {
        RandomSource random = RandomSource.create(19);
        for (int x = 203; x <= 228; x++) for (int z = 187; z <= 213; z++) {
            BlockPos ground = new BlockPos(x, -61, z), above = ground.above();
            if (x >= POND_X0 && x <= POND_X1 && z >= POND_Z0 && z <= POND_Z1) {
                level.setBlock(ground, Blocks.WATER.defaultBlockState(), 2);
                level.setBlock(ground.below(), Blocks.WATER.defaultBlockState(), 2);
                continue;
            }
            float roll = random.nextFloat();
            if (roll < .42F) level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), 2);
            else if (roll < .47F) level.setBlock(above, (random.nextBoolean() ? Blocks.POPPY : Blocks.DANDELION).defaultBlockState(), 2);
            else if (roll < .52F) {
                level.setBlock(above, Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), 2);
                level.setBlock(above.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
            }
        }
        // A tree.
        BlockPos trunk = new BlockPos(220, -60, 207);
        for (int y = 0; y < 5; y++) level.setBlock(trunk.above(y), Blocks.OAK_LOG.defaultBlockState(), 2);
        var leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 3; y <= 6; y++) {
            int r = y >= 5 ? 1 : 2;
            if (Math.abs(dx) > r || Math.abs(dz) > r || dx == 0 && dz == 0 && y < 5) continue;
            level.setBlock(trunk.offset(dx, y, dz), leaves, 2);
        }
        // A wooden hut.
        for (int x = 222; x <= 226; x++) for (int z = 191; z <= 195; z++) for (int y = -60; y <= -57; y++) {
            boolean wall = x == 222 || x == 226 || z == 191 || z == 195, roof = y == -57;
            if (roof || wall && !(x == 222 && z == 193 && y < -58)) level.setBlock(new BlockPos(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), 2);
            else level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /**
     * Days of the flare's sun on the scene, quickly: every column looked at {@code passes} times as its heat would
     * (flare/FlareLand), and, if {@code fires}, the tree's crown and the hut's roof each catching fire once.
     */
    static void timelapse(ServerLevel level, int passes, boolean fires) {
        RandomSource random = RandomSource.create(7);
        float swelter = FlareData.get(level.getServer()).swelter();
        for (int pass = 0; pass < passes; pass++)
            for (int x = SCENE.getX() - 16; x <= SCENE.getX() + 16; x++)
                for (int z = SCENE.getZ() - 16; z <= SCENE.getZ() + 16; z++)
                    FlareLand.column(level, new BlockPos(x, 0, z), random, 1, swelter, true, false);
        if (!fires) return;
        for (BlockPos top : new BlockPos[] {new BlockPos(220, 0, 207), new BlockPos(219, 0, 208), new BlockPos(224, 0, 193)})
            for (int i = 0; i < 4000; i++) if (FlareLand.column(level, top, random, 1, swelter, false, true) == FlareLand.Change.KINDLED) break;
    }

    /** Fresh animals in the scene, so the shot shows the heat on them now (a day of it would have burned them). */
    static void animals(ServerLevel level) {
        for (Mob m : HERD) m.discard();
        HERD.clear();
        EntityType<?>[] kinds = {EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.COW, EntityType.PIG, EntityType.SHEEP, EntityType.COW, EntityType.CHICKEN};
        for (int i = 0; i < kinds.length; i++) {
            if (!(kinds[i].create(level) instanceof Mob mob)) continue;
            mob.moveTo(216.5 + (i % 4) * 2.2, -60, 194.5 + (i / 4) * 9 + (i % 2), i * 40, 0);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            HERD.add(mob);
        }
    }

    /** The land and the living as the photographs should show them. */
    static void judge(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int grass = 0, dead = 0, parched = 0;
        for (int x = SCENE.getX() - 12; x <= SCENE.getX() + 12; x++) for (int z = SCENE.getZ() - 12; z <= SCENE.getZ() + 12; z++) {
            var top = level.getBlockState(new BlockPos(x, -61, z));
            if (top.is(Blocks.GRASS_BLOCK)) grass++;
            else if (top.is(Blocks.DIRT)) dead++;
            else if (top.is(Blocks.COARSE_DIRT)) parched++;
        }
        PreviewQuiet.check("FLARE_PREVIEW", grass < (dead + parched) / 4 && parched > dead,
                "at its worst the grass is dead and the ground parched: " + grass + " grass, " + dead + " dirt, " + parched + " coarse dirt");
        long lying = HERD.stream().filter(m -> m.isAlive() && HeatFatigue.lying(m)).count();
        long alive = HERD.stream().filter(Mob::isAlive).count();
        PreviewQuiet.check("FLARE_PREVIEW", alive > 0 && lying == alive, "at its worst every animal lies down: " + lying + " of " + alive);
        PreviewQuiet.check("FLARE_PREVIEW", FlareGeometry.boiling(com.jayptucker.heroesevolved.client.FlareClient.swelter()),
                "this client knows open water boils: " + com.jayptucker.heroesevolved.client.FlareClient.swelter());
        PreviewQuiet.report("FLARE_PREVIEW shader pack " + (com.jayptucker.heroesevolved.compat.iris.IrisLink.shadersOn()
                ? "on, its sun " + (com.jayptucker.heroesevolved.compat.iris.IrisLink.roundSun() ? "round" : "square") : "off: the sun is square"));
        SolarFlare.clear(server);
    }

    @SubscribeEvent
    public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        pending = null;
    }
}
