package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.meteor.Impact;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Meteors into the sea, photographed from the side (December 2026, step 5 of the meteor rework: "random landings", the
 * sea among them). On a flat ocean twelve blocks deep with a sand island by the camera: a great meteor with no village
 * under it (its bar, "Into the sea"), its flash and ring, the crown of water rising and falling, the jet climbing out of
 * the middle, the steam, and the foam left after; then a falling star splashing down nearer the island. Fails if either
 * dug a crater, the sea over the great one's landing is gone, or its meteorite isn't on the bed. Run with
 * {@code ./gradlew runClient --init-script tools/meteor-sea-preview.init.gradle}; shots land in
 * {@code build/meteor-sea-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MeteorSeaPreview {
    private static final int PHOTOS = 17;
    /** The sea's surface: water up to y -8 in this world, so a landing on it is at y -7; its bed (sand) tops at y -20. */
    private static final int SURFACE = -7, BED = -20;
    private static final int X = 400, Z = 0;
    private static final Vec3 LAND = new Vec3(X + 0.5, SURFACE, Z + 0.5), STAR = LAND.add(-36, 0, -10);
    /** The island, off to one side of both shots so it frames them without hiding either landing. */
    private static final int[] ISLAND = {-62, -18};
    private static final Vec3 SIDE = LAND.add(-82, 9, -52), SIDE_LOOK = LAND.add(0, 16, 0);
    private static final Vec3 NEAR = LAND.add(-44, 5, -28), NEAR_LOOK = LAND.add(0, 10, 0);
    private static final Vec3 STAR_SIDE = STAR.add(-20, 5, 18), STAR_LOOK = STAR.add(0, 3, 0);

    private static boolean started;
    private static int ticks, age, photos, landedAt = -1, starAt = -1;
    private static String pending;
    private static Meteor meteor;

    private MeteorSeaPreview() {}

    private static boolean on() { return Boolean.getBoolean("heroes.preview.meteorsea"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("meteor sea step at " + age, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) { mc.execute(() -> TempestCamera.fix(at, look)); }

    private static void shot(String name) { pending = "sea-" + name + ".png"; }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) { level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_ALL); }

    /** A flat ocean: bedrock, forty blocks of stone, four of sand (top y -20), twelve of water (top y -8). */
    private static WorldDimensions sea(net.minecraft.core.RegistryAccess access) {
        WorldDimensions flat = access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions();
        var biomes = access.lookupOrThrow(Registries.BIOME);
        FlatLevelGeneratorSettings settings = FlatLevelGeneratorSettings.getDefault(biomes, access.lookupOrThrow(Registries.STRUCTURE_SET),
                access.lookupOrThrow(Registries.PLACED_FEATURE)).withBiomeAndLayers(List.of(new FlatLayerInfo(1, Blocks.BEDROCK),
                new FlatLayerInfo(40, Blocks.STONE), new FlatLayerInfo(4, Blocks.SAND), new FlatLayerInfo(12, Blocks.WATER)),
                Optional.empty(), biomes.getOrThrow(Biomes.OCEAN));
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
            mc.createWorldOpenFlows().createFreshLevel("MeteorSea-" + System.currentTimeMillis(),
                    new LevelSettings("Meteor sea preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(87L, false, false), MeteorSeaPreview::sea, mc.screen);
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
                p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 900, 0, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(5_000);
                level.setWeatherParameters(24000, 0, false, false);
                for (int cx = (X - 112) >> 4; cx <= (X + 112) >> 4; cx++)
                    for (int cz = (Z - 112) >> 4; cz <= (Z + 112) >> 4; cz++) level.setChunkForced(cx, cz, true);
                p.teleportTo(level, SIDE.x, SIDE.y, SIDE.z, 0, 20);
            });
            return;
        }
        if (age == 130) { server(mc, p -> island(p.serverLevel())); return; }
        // Forcing 196 chunks puts the integrated server two seconds behind, and it then runs double speed to catch up while
        // this script counts real ticks: start once it has, or every shot lands on a piece twice as old as its name says.
        if (age < 400) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 400);
    }

    /** A sand island with a dock and two palms, for scale: the sea round it is the open sea a great meteor looks for. */
    private static void island(ServerLevel level) {
        int cx = X + ISLAND[0], cz = Z + ISLAND[1];
        for (int dx = -9; dx <= 9; dx++)
            for (int dz = -9; dz <= 9; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 9) continue;
                int top = SURFACE - 1 + (d < 4 ? 2 : d < 7 ? 1 : 0);
                for (int y = BED; y <= top; y++) set(level, cx + dx, y, cz + dz, Blocks.SAND.defaultBlockState());
            }
        // The dock, out toward where the great one comes down.
        for (int i = 6; i <= 15; i++) {
            set(level, cx + i, SURFACE, cz + i / 2, Blocks.SPRUCE_PLANKS.defaultBlockState());
            if (i % 3 == 0) for (int y = BED; y < SURFACE; y++) set(level, cx + i, y, cz + i / 2, Blocks.SPRUCE_LOG.defaultBlockState());
        }
        for (int[] palm : new int[][] {{-2, 1}, {2, -3}}) {
            int px = cx + palm[0], pz = cz + palm[1], base = SURFACE + 2;
            for (int y = 0; y < 6; y++) set(level, px + (y > 3 ? 1 : 0), base + y, pz, Blocks.JUNGLE_LOG.defaultBlockState());
            int top = base + 6;
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++)
                    if (Math.abs(dx) + Math.abs(dz) <= 2)
                        set(level, px + 1 + dx, top - (Math.abs(dx) + Math.abs(dz) == 2 ? 1 : 0), pz + dz,
                                Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        }
        System.out.println("METEOR_SEA_PREVIEW staged: open sea at " + BlockPos.containing(LAND).toShortString() + " ("
                + Meteors.wet(level, LAND) + " wet), island at " + cx + "," + cz);
    }

    private static void script(Minecraft mc, int t) {
        if (t == 0) {
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            camera(mc, SIDE, SIDE_LOOK);
            server(mc, p -> {
                meteor = Meteors.drop(p.serverLevel(), LAND, true, 2400, Math.PI * 0.25 + 0.3, null);
                Meteors.fallen(meteor, 0.95F);
            });
        }
        if (t == 28) mc.gui.getChat().clearMessages(false);
        if (t == 30) shot("01-bar-into-the-sea");
        if (t == 34) mc.options.hideGui = true;
        if (t == 40) server(mc, p -> Meteors.hurry(meteor, 40));
        if (t == 50) shot("02-before");
        if (landedAt < 0 && t > 40 && !SetPieceClient.running(Piece.METEOR_IMPACT).isEmpty()) landedAt = t;
        if (landedAt < 0) {
            if (t > 140) { PreviewQuiet.report("METEOR_SEA_PREVIEW FAIL it never landed"); finish(mc); }
            return;
        }
        int s = t - landedAt;
        switch (s) {
            case 1 -> shot("03-flash");
            case 8 -> shot("04-ring-crown-rising");
            case 22 -> shot("05-crown");
            case 40 -> shot("06-crown-highest");
            case 41 -> camera(mc, NEAR, NEAR_LOOK);
            case 46 -> shot("07-crown-near");
            case 47 -> camera(mc, SIDE, SIDE_LOOK);
            case 66 -> shot("08-crown-falls-jet-rises");
            case 94 -> shot("09-jet-highest");
            case 130 -> shot("10-jet-falls-steam");
            case 150 -> camera(mc, LAND.add(0, 50, -26), LAND);
            case 156 -> shot("11-above");
            case 157 -> camera(mc, SIDE, SIDE_LOOK);
            case 200 -> shot("12-steam");
            case 250 -> shot("13-foam-after");
            case 290 -> server(mc, p -> check(p.serverLevel(), true));
            case 306 -> {
                camera(mc, STAR_SIDE, STAR_LOOK);
                server(mc, p -> Meteors.drop(p.serverLevel(), STAR, false, 60, Math.PI * 0.7, null));
            }
            default -> { }
        }
        // The great one's landing piece has ended by now (300 ticks), so the next one running is the falling star's.
        if (s > 320 && starAt < 0 && !SetPieceClient.running(Piece.METEOR_IMPACT).isEmpty()) starAt = t;
        if (s > 306 && starAt < 0) {
            if (s > 460) { PreviewQuiet.report("METEOR_SEA_PREVIEW FAIL the falling star never landed"); finish(mc); }
            return;
        }
        if (starAt < 0) return;
        switch (t - starAt) {
            case 1 -> shot("14-star-flash");
            case 10 -> shot("15-star-crown");
            case 40 -> shot("16-star-jet");
            case 90 -> { shot("17-star-steam"); server(mc, p -> check(p.serverLevel(), false)); }
            case 100 -> finish(mc);
            default -> { }
        }
    }

    /** What the landing did: in water, no crater, the sea still over it, its meteorite on the bed. */
    private static void check(ServerLevel level, boolean great) {
        Impact impact = Impact.last();
        if (impact == null) { PreviewQuiet.report("METEOR_SEA_PREVIEW FAIL no landing ran"); return; }
        Vec3 at = great ? LAND : STAR;
        BlockPos top = BlockPos.containing(at);
        boolean sea = level.getFluidState(top.below()).is(FluidTags.WATER) && level.getFluidState(top.below(6)).is(FluidTags.WATER);
        boolean bed = false;
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-2, BED - SURFACE - 2, -2), top.offset(2, BED - SURFACE + 2, 2)))
            if (level.getBlockState(p).is(ModBlocks.HELIXITE_METEORITE.get())) { bed = true; break; }
        String name = great ? "the great one" : "the falling star";
        System.out.println("METEOR_SEA_PREVIEW " + name + ": " + impact.describe() + ", slowest tick " + String.format("%.1f", impact.slowest()) + " ms");
        PreviewQuiet.check("METEOR_SEA_PREVIEW", impact.wet() && impact.dug() == 0, name + " came down in water and dug nothing (" + impact.dug() + ")");
        PreviewQuiet.check("METEOR_SEA_PREVIEW", sea, name + "'s sea is still over where it struck");
        PreviewQuiet.check("METEOR_SEA_PREVIEW", bed, name + "'s meteorite lies on the bed");
    }

    private static void finish(Minecraft mc) {
        System.out.println("METEOR_SEA_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
        if (photos < PHOTOS) PreviewQuiet.report("METEOR_SEA_PREVIEW FAIL only " + photos + " photos");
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
            // The set piece's own clock beside the script's, so a shot that looks early or late can be told apart from a
            // drawing that runs at the wrong speed.
            StringBuilder ages = new StringBuilder();
            for (var a : SetPieceClient.running(Piece.METEOR_IMPACT)) ages.append(' ').append(String.format("%.1f", a.age(0)));
            System.out.println("METEOR_SEA_CAPTURE " + pending + " (piece age" + (ages.isEmpty() ? " none" : ages) + ", " + mc.getFps() + " fps)");
        } catch (Exception ex) { PreviewQuiet.report("METEOR_SEA_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
