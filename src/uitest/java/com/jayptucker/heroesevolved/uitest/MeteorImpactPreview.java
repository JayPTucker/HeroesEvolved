package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.meteor.Impact;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.Tags;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A great meteor's landing, photographed from the side (December 2026, step 3 of the meteor rework: "explosions are
 * bigger, especially the great meteor's"). On deep flat ground (sixty blocks of stone, so its crater is whole rather than
 * stopped by bedrock a few blocks down), in a forest with a hamlet of cottages with glass windows inside its blast, a
 * greenhouse inside its ring and a cottage past it. Shots: just before, the flash, the ring running out over the forest
 * and stopping, the dust column rising and hanging and thinning, then after the dust the same view, the crater from
 * above and from its rim, trees felled away from it, a cottage's broken windows and the far cottage's whole ones. Logs
 * what the landing did and its slowest tick, and fails if no window inside broke, one past the ring did, trees inside the
 * felling ring still stand, the crater is shallow, or a tick took too long. Run with
 * {@code ./gradlew runClient --init-script tools/meteor-impact-preview.init.gradle}; shots land in
 * {@code build/meteor-impact-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MeteorImpactPreview {
    private static final int PHOTOS = 15;
    /** Where it lands: the ground's top is at y -1 in this world, so things stand at y 0. */
    private static final int X = 400, Z = 0;
    private static final Vec3 LAND = new Vec3(X + 0.5, 0, Z + 0.5);
    /** The side view: off to the south-west, across a clearing kept open in the forest. */
    private static final Vec3 SIDE = LAND.add(-70, 16, -44), SIDE_LOOK = LAND.add(0, 9, 0);
    /** The cottages inside the blast, the greenhouse inside the ring, and the cottage past it (offsets from where it lands). */
    private static final int[][] COTTAGES = {{-6, 24}, {8, 26}, {22, 18}};
    private static final int[] GREENHOUSE = {38, 30}, FAR = {60, 44};
    /** The most one tick of the landing may take, in milliseconds. */
    private static final double SLOWEST = 50;

    private static boolean started;
    private static int ticks, age, photos, landedAt = -1;
    private static String pending;
    private static Meteor meteor;
    private static int nearGlass, greenGlass, farGlass, standing;

    private MeteorImpactPreview() {}

    private static boolean on() { return Boolean.getBoolean("heroes.preview.meteorimpact"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("meteor impact step at " + age, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) { mc.execute(() -> TempestCamera.fix(at, look)); }

    private static void shot(String name) { pending = "impact-" + name + ".png"; }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) { level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_ALL); }

    /** Deep flat ground: bedrock, sixty blocks of stone, four of dirt, grass on top (y -1). */
    private static WorldDimensions deep(net.minecraft.core.RegistryAccess access) {
        WorldDimensions flat = access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions();
        var biomes = access.lookupOrThrow(Registries.BIOME);
        FlatLevelGeneratorSettings settings = FlatLevelGeneratorSettings.getDefault(biomes, access.lookupOrThrow(Registries.STRUCTURE_SET),
                access.lookupOrThrow(Registries.PLACED_FEATURE)).withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.BEDROCK),
                new FlatLayerInfo(58, Blocks.STONE), new FlatLayerInfo(4, Blocks.DIRT), new FlatLayerInfo(1, Blocks.GRASS_BLOCK)),
                Optional.empty(), biomes.getOrThrow(Biomes.PLAINS));
        return flat.replaceOverworldGenerator(access, new FlatLevelSource(settings));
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
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("MeteorImpact-" + System.currentTimeMillis(),
                    new LevelSettings("Meteor impact preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(87L, false, false), MeteorImpactPreview::deep, mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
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
                for (int cx = (X - 112) >> 4; cx <= (X + 112) >> 4; cx++)
                    for (int cz = (Z - 112) >> 4; cz <= (Z + 112) >> 4; cz++) level.setChunkForced(cx, cz, true);
                p.teleportTo(level, SIDE.x, SIDE.y, SIDE.z, 0, 20);
            });
            return;
        }
        if (age == 130) { server(mc, p -> stage(p.serverLevel())); return; }
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 160);
    }

    // ------------------------------------------------------------------
    // The scene
    // ------------------------------------------------------------------

    private static void stage(ServerLevel level) {
        for (int[] c : COTTAGES) cottage(level, X + c[0], Z + c[1]);
        cottage(level, X + FAR[0], Z + FAR[1]);
        greenhouse(level, X + GREENHOUSE[0], Z + GREENHOUSE[1]);
        int planted = forest(level);
        nearGlass = 0;
        for (int[] c : COTTAGES) nearGlass += glass(level, X + c[0], Z + c[1], 3);
        greenGlass = glass(level, X + GREENHOUSE[0], Z + GREENHOUSE[1], 2);
        farGlass = glass(level, X + FAR[0], Z + FAR[1], 3);
        standing = standing(level);
        System.out.println("METEOR_IMPACT_PREVIEW staged: " + planted + " trees (" + standing + " inside where trees fall), windows "
                + nearGlass + " in the blast, " + greenGlass + " in the greenhouse, " + farGlass + " past the ring");
    }

    /** A cottage of seven by seven round {@code cx, cz}: log corners, plank walls, two glass panes each side of every wall's middle, a door, a flat roof. */
    private static void cottage(ServerLevel level, int cx, int cz) {
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                set(level, cx + dx, -1, cz + dz, Blocks.COBBLESTONE.defaultBlockState());
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3, corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                int along = Math.abs(dx) == 3 ? dz : dx;
                for (int y = 0; y <= 3; y++) {
                    BlockState s = Blocks.AIR.defaultBlockState();
                    if (corner) s = Blocks.OAK_LOG.defaultBlockState();
                    else if (edge) {
                        boolean door = dz == -3 && dx == 0 && y <= 1;
                        boolean window = (y == 1 || y == 2) && Math.abs(along) == 1 && !(dz == -3 && dx == 0);
                        s = door ? Blocks.AIR.defaultBlockState() : window ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
                    }
                    set(level, cx + dx, y, cz + dz, s);
                }
            }
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) set(level, cx + dx, 4, cz + dz, Blocks.SPRUCE_PLANKS.defaultBlockState());
        joinPanes(level, cx, cz, 3);
    }

    /** A greenhouse of five by five round {@code cx, cz}, all glass. */
    private static void greenhouse(ServerLevel level, int cx, int cz) {
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                set(level, cx + dx, -1, cz + dz, Blocks.FARMLAND.defaultBlockState());
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int y = 0; y <= 2; y++) set(level, cx + dx, y, cz + dz, edge ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState());
                set(level, cx + dx, 3, cz + dz, Blocks.GLASS.defaultBlockState());
            }
    }

    /** Panes set block by block stand as posts: let each join its neighbours, as one placed by hand would. */
    private static void joinPanes(ServerLevel level, int cx, int cz, int r) {
        for (BlockPos p : BlockPos.betweenClosed(cx - r, 0, cz - r, cx + r, 3, cz + r)) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.GLASS_PANE)) level.setBlock(p, Block.updateFromNeighbourShapes(s, level, p), Block.UPDATE_ALL);
        }
    }

    /** Grown trees round where it lands, out past where trees fall, leaving the cottages and the camera's clearing open. */
    private static int forest(ServerLevel level) {
        RandomSource r = RandomSource.create(1400);
        var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        double camera = Math.atan2(SIDE.z - LAND.z, SIDE.x - LAND.x);
        int planted = 0;
        for (int i = 0; i < 900 && planted < 150; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 19 + r.nextDouble() * 58;
            double off = Math.abs(Math.atan2(Math.sin(a - camera), Math.cos(a - camera)));
            if (off < 0.5) continue;
            int tx = X + (int) Math.round(Math.cos(a) * d), tz = Z + (int) Math.round(Math.sin(a) * d);
            if (nearBuilding(tx, tz)) continue;
            BlockPos at = new BlockPos(tx, 0, tz);
            if (!level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || !level.getBlockState(at).isAir()) continue;
            float roll = r.nextFloat();
            var key = roll < 0.5F ? TreeFeatures.OAK : roll < 0.8F ? TreeFeatures.BIRCH : TreeFeatures.FANCY_OAK;
            if (features.getHolderOrThrow(key).value().place(level, level.getChunkSource().getGenerator(), r, at)) planted++;
        }
        return planted;
    }

    private static boolean nearBuilding(int x, int z) {
        for (int[] c : COTTAGES) if (Math.abs(x - X - c[0]) <= 6 && Math.abs(z - Z - c[1]) <= 6) return true;
        return Math.abs(x - X - GREENHOUSE[0]) <= 5 && Math.abs(z - Z - GREENHOUSE[1]) <= 5
                || Math.abs(x - X - FAR[0]) <= 6 && Math.abs(z - Z - FAR[1]) <= 6;
    }

    /** Glass blocks and panes round {@code cx, cz}. */
    private static int glass(ServerLevel level, int cx, int cz, int r) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(cx - r, 0, cz - r, cx + r, 3, cz + r)) {
            BlockState s = level.getBlockState(p);
            if (s.is(Tags.Blocks.GLASS_BLOCKS) || s.is(Tags.Blocks.GLASS_PANES)) n++;
        }
        return n;
    }

    /** A tree's trunk at {@code foot}: three logs up from soil (a cottage's corner post stands on its cobble footing). */
    private static boolean trunk(ServerLevel level, BlockPos foot) {
        return level.getBlockState(foot.below()).is(BlockTags.DIRT) && level.getBlockState(foot).is(BlockTags.LOGS)
                && level.getBlockState(foot.above()).is(BlockTags.LOGS) && level.getBlockState(foot.above(2)).is(BlockTags.LOGS);
    }

    /** Trunks still standing (three logs up from the soil) where trees fall: past the crater's edge, inside the felling ring. */
    private static int standing(ServerLevel level) {
        float shock = MeteorGeometry.GREAT_SHOCK * MeteorGeometry.TREES, crater = MeteorGeometry.GREAT_CRATER;
        int n = 0, r = (int) Math.ceil(shock);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= crater + 4 || d > shock - 1) continue;
                BlockPos foot = new BlockPos(X + dx, 0, Z + dz);
                if (trunk(level, foot)) n++;
            }
        return n;
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    private static void script(Minecraft mc, int t) {
        if (t == 0) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            camera(mc, SIDE, SIDE_LOOK);
            server(mc, p -> {
                meteor = Meteors.drop(p.serverLevel(), LAND, true, 2400, Math.PI * 0.25 + 0.3, BlockPos.containing(LAND));
                Meteors.fallen(meteor, 0.95F);
            });
        }
        if (t == 40) server(mc, p -> Meteors.hurry(meteor, 40));
        if (t == 62) shot("01-before");
        if (landedAt < 0 && t > 40 && !SetPieceClient.running(Piece.METEOR_IMPACT).isEmpty()) landedAt = t;
        if (landedAt < 0) {
            if (t > 140) { PreviewQuiet.report("METEOR_IMPACT_PREVIEW FAIL it never landed"); finish(mc); }
            return;
        }
        int s = t - landedAt;
        switch (s) {
            case 1 -> shot("02-flash");
            case 4 -> shot("03-ring-early");
            case 10 -> shot("04-ring");
            case 18 -> shot("05-ring-wide");
            case 27 -> shot("06-ring-stops");
            case 60 -> shot("07-column");
            case 150 -> shot("08-column-hangs");
            case 250 -> shot("09-dust-thins");
            case 320 -> { shot("10-after"); server(mc, p -> check(p.serverLevel())); }
            case 324 -> camera(mc, LAND.add(0, 80, -34), LAND);
            case 330 -> shot("11-above");
            case 334 -> camera(mc, LAND.add(-22, 7, -14), LAND.add(0, -6, 0));
            case 340 -> shot("12-crater");
            case 344 -> camera(mc, LAND.add(-14, 16, 6), LAND.add(-40, 0, 22));
            case 350 -> shot("13-felled");
            case 354 -> camera(mc, LAND.add(COTTAGES[1][0] - 1, 3, COTTAGES[1][1] - 12), LAND.add(COTTAGES[1][0], 1.5, COTTAGES[1][1]));
            case 360 -> shot("14-cottage-windows");
            case 364 -> camera(mc, LAND.add(FAR[0] - 8, 3, FAR[1] - 10), LAND.add(FAR[0], 1.5, FAR[1]));
            case 370 -> shot("15-far-cottage");
            case 380 -> finish(mc);
            default -> { }
        }
    }

    /** What the landing did, against what was staged. */
    private static void check(ServerLevel level) {
        Impact impact = Impact.last();
        if (impact == null) { PreviewQuiet.report("METEOR_IMPACT_PREVIEW FAIL no landing ran"); return; }
        int near = 0;
        for (int[] c : COTTAGES) near += glass(level, X + c[0], Z + c[1], 3);
        int green = glass(level, X + GREENHOUSE[0], Z + GREENHOUSE[1], 2), far = glass(level, X + FAR[0], Z + FAR[1], 3), left = standing(level);
        int hanging = hanging(level);
        System.out.println("METEOR_IMPACT_PREVIEW landing: " + impact.describe() + ", slowest tick " + String.format("%.1f", impact.slowest()) + " ms");
        System.out.println("METEOR_IMPACT_PREVIEW windows left: " + near + " of " + nearGlass + " in the blast, " + green + " of " + greenGlass
                + " in the greenhouse, " + far + " of " + farGlass + " past the ring; trunks standing where trees fall " + left + " of " + standing
                + "; leaves left hanging " + hanging);
        if (left > 0) explainStanding(level);
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", impact.done(), "the landing is over");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", near <= nearGlass / 6, "windows in the blast broke (" + near + " of " + nearGlass + " left)");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", green < greenGlass, "some of the greenhouse inside the ring broke (" + green + " of " + greenGlass + " left)");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", far == farGlass && farGlass > 0, "windows past the ring are whole (" + far + " of " + farGlass + ")");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", standing > 10 && left <= standing / 10, "trees where trees fall were felled (" + left + " of " + standing + " stand)");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", hanging <= 8, "no leaves are left hanging where trees fell (" + hanging + ")");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", impact.dug() > 2000, "the crater is deep (" + impact.dug() + " blocks dug)");
        PreviewQuiet.check("METEOR_IMPACT_PREVIEW", impact.slowest() < SLOWEST, "no tick of it took long (" + String.format("%.1f", impact.slowest()) + " ms)");
    }

    /**
     * Grown leaves inside the ring with no log near enough to hold them (their distance 7): what a fallen tree left
     * hanging in the air, until it decays. A few of them are printed with where they are.
     */
    private static int hanging(ServerLevel level) {
        int n = 0, r = (int) Math.ceil(MeteorGeometry.GREAT_SHOCK);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                for (int y = 0; y < 40; y++) {
                    BlockState s = level.getBlockState(p.set(X + dx, y, Z + dz));
                    if (!(s.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) || s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                            || s.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) < 7) continue;
                    if (n++ < 12) System.out.println("METEOR_IMPACT_PREVIEW hanging leaf " + dx + "," + y + "," + dz + " d "
                            + String.format("%.1f", Math.sqrt(dx * dx + dz * dz)));
                }
            }
        return n;
    }

    /** Each trunk still standing where trees fall: how far off, what it stands on, how tall, what leaves are round its top. */
    private static void explainStanding(ServerLevel level) {
        float shock = MeteorGeometry.GREAT_SHOCK * MeteorGeometry.TREES, crater = MeteorGeometry.GREAT_CRATER;
        int r = (int) Math.ceil(shock);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= crater + 4 || d > shock - 1) continue;
                BlockPos foot = new BlockPos(X + dx, 0, Z + dz);
                if (!trunk(level, foot)) continue;
                int h = 1;
                while (h < 40 && level.getBlockState(foot.above(h)).is(BlockTags.LOGS)) h++;
                BlockPos top = foot.above(h - 1);
                int grown = 0, placed = 0;
                for (BlockPos q : BlockPos.betweenClosed(top.offset(-2, -1, -2), top.offset(2, 2, 2))) {
                    BlockState s = level.getBlockState(q);
                    if (s.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)
                        if (s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) placed++; else grown++;
                }
                int above = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, foot.getX(), foot.getZ());
                System.out.println("METEOR_IMPACT_PREVIEW standing " + dx + "," + dz + " d " + String.format("%.1f", d) + " on "
                        + level.getBlockState(foot.below()).getBlock() + " " + level.getBlockState(foot).getBlock() + " height " + h
                        + " leaves grown " + grown + " placed " + placed + " column top " + above
                        + " player-built " + com.jayptucker.heroesevolved.village.PlayerBuilt.is(level, foot));
            }
    }

    private static void finish(Minecraft mc) {
        System.out.println("METEOR_IMPACT_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
        if (photos < PHOTOS) PreviewQuiet.report("METEOR_IMPACT_PREVIEW FAIL only " + photos + " photos");
        PreviewQuiet.quit();
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("METEOR_IMPACT_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("METEOR_IMPACT_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
