package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The Bureau's places (tools/generate-outposts.py), each placed from its exported template as world generation places it,
 * in a flat world with sixty blocks of ground, and photographed from the spots listed in {@code tools/outpost-shots.txt}
 * (one a line: {@code <template> <shot> <eye x y z> <look x y z> [night]}, in the drawing's own coordinates). Run with
 * {@code ./gradlew runClient --init-script tools/outpost-preview.init.gradle [-Ponly=relay_station]}; shots land in
 * {@code build/outpost-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class OutpostPreview {
    private record Shot(String template, String name, Vec3 eye, Vec3 look, boolean night) {}

    /** The top block of the flat world's ground, and which layer of each drawing lies there. */
    private static final int GROUND = 0;
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static final List<String> PLACED = new ArrayList<>();
    private static boolean started, over;
    private static int ticks, age, index, wait;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.outposts"); }

    private static BlockPos origin(String template) {
        int i = PLACED.indexOf(template);
        return new BlockPos(300 + 160 * i, GROUND - com.jayptucker.heroesevolved.structure.Blueprint.load("outpost/" + template).anchorY, 300);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.gamma().set(.5);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Outposts-" + System.currentTimeMillis(),
                    new LevelSettings("Outpost preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(7L, false, false),
                    access -> {
                        var flat = FlatLevelGeneratorSettings.getDefault(access.lookupOrThrow(Registries.BIOME), access.lookupOrThrow(Registries.STRUCTURE_SET),
                                access.lookupOrThrow(Registries.PLACED_FEATURE));
                        flat.getLayersInfo().clear();
                        flat.getLayersInfo().add(new FlatLayerInfo(61, Blocks.STONE));
                        flat.getLayersInfo().add(new FlatLayerInfo(3, Blocks.DIRT));
                        flat.getLayersInfo().add(new FlatLayerInfo(1, Blocks.GRASS_BLOCK));
                        flat.updateLayers();
                        return access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions()
                                .replaceOverworldGenerator(access, new FlatLevelSource(flat));
                    }, mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        if (age < 80) return;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 80) {
            read();
            mc.options.renderDistance().set(10);
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                p.setGameMode(GameType.SPECTATOR);
                for (String t : PLACED) place(server.overworld(), t);
            });
            wait = age + 60;
            return;
        }
        if (age < wait || pending != null || over) return;
        if (index >= 2 * SHOTS.size()) { over = true; PreviewQuiet.quit(); return; }
        Shot s = SHOTS.get(index / 2);
        if (index++ % 2 == 1) { pending = s.template + "-" + s.name + ".png"; return; }
        BlockPos o = origin(s.template);
        Vec3 eye = s.eye.add(o.getX(), o.getY(), o.getZ()), look = s.look.add(o.getX(), o.getY(), o.getZ());
        boolean far = index <= 2 || !SHOTS.get(index / 2 - (index / 2 > 0 ? 1 : 0)).template.equals(s.template);
        server.execute(() -> {
            server.overworld().setDayTime(s.night ? 14_500 : 3_000);
            server.getPlayerList().getPlayer(id).teleportTo(server.overworld(), eye.x, eye.y, eye.z, 0, 0);
        });
        TempestCamera.fix(eye, look);
        wait = age + (far ? 100 : 30);
    }

    private static void read() {
        String only = System.getProperty("heroes.preview.outposts.only", "");
        try {
            for (String line : Files.readAllLines(Path.of(System.getProperty("heroes.preview.outposts.shots")))) {
                String[] w = line.trim().split("\\s+");
                if (w.length < 8 || line.startsWith("#") || !only.isEmpty() && !w[0].equals(only)) continue;
                double[] n = new double[6];
                for (int i = 0; i < 6; i++) n[i] = Double.parseDouble(w[2 + i]);
                SHOTS.add(new Shot(w[0], w[1], new Vec3(n[0], n[1], n[2]), new Vec3(n[3], n[4], n[5]), w.length > 8 && w[8].equals("night")));
                if (!PLACED.contains(w[0])) PLACED.add(w[0]);
            }
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException(error); }
    }

    private static void place(ServerLevel level, String template) {
        BlockPos at = origin(template);
        var t = level.getStructureManager().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "outpost/" + template)).orElseThrow();
        for (int x = at.getX() - 16; x <= at.getX() + t.getSize().getX() + 16; x += 16)
            for (int z = at.getZ() - 16; z <= at.getZ() + t.getSize().getZ() + 16; z += 16) level.setChunkForced(x >> 4, z >> 4, true);
        t.placeInWorld(level, at, at, new StructurePlaceSettings().setKnownShape(true).setFinalizeEntities(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        System.out.println("OUTPOST placed " + template + " at " + at.toShortString() + ", " + t.getSize());
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(pending));
            System.out.println("OUTPOST_CAPTURE " + pending);
        } catch (Exception error) { PreviewQuiet.report("OUTPOST FAIL capture: " + error); }
        pending = null;
        wait = age + 2;
    }
}
