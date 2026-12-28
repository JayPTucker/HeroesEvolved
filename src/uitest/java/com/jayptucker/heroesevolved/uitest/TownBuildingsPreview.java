package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A town's buildings side by side along one street in a flat world, each photographed as somebody walking past sees it: from
 * across the street at eye height, from either corner, from behind, in its rooms, and at night; then the whole street. Run with
 * {@code tools/preview.py town-buildings [-Pbuildings=shops/bakery,civic/library] [-Pviews=front,night]}; the names are
 * templates under {@code town/}. Shots land in {@code build/town-buildings-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TownBuildingsPreview {
    /** Eye and target of each room worth a look, on the building's own drawing: {@code x, y, z, x, y, z}. */
    private static final Map<String, double[][]> ROOMS = Map.ofEntries(
            Map.entry("shops/bakery", new double[][] {{8.5, 2.7, 3.4, 3, 1.6, 9}, {9.4, 7.8, 5.4, 4, 6.6, 1.5}, {3.5, 7.7, 7.4, 8, 6.8, 11.5}}),
            Map.entry("civic/fire_station", new double[][] {{7, 3, 13.5, 13, 2, 2}, {16.5, 9, 13.5, 6, 7, 2}, {4.6, 2.7, 6.4, 2, 1.5, 13.5}}),
            Map.entry("civic/library", new double[][] {{8.5, 4, 5.4, 8, 5, 14}, {3.5, 8.7, 13.5, 13, 5, 5}, {12.5, 3.6, 13.4, 6, 4, 5}}),
            Map.entry("civic/school", new double[][] {{2.4, 3.2, 11.4, 9, 2, 4}, {18.6, 3.2, 11.4, 12, 2, 4}, {10.5, 5, 23, 10, 1, 14}}),
            Map.entry("civic/clinic", new double[][] {{9.5, 3, 4.4, 1, 1.6, 8}, {9.5, 3, 11.4, 1, 1.4, 9}, {8.5, 8, 11.4, 1, 6.8, 2}, {9.5, 12.5, 11.5, 3, 10, 2}}),
            Map.entry("civic/park", new double[][] {{8.5, 2.7, 0.5, 5, 2.4, 10}, {15.5, 4, 15.5, 10, 0, 6}}),
            Map.entry("landmarks/windmill", new double[][] {{11, 2.8, 6.5, 6, 2, 12}, {10.6, 8.8, 11, 5, 7.5, 7}, {6.6, 14.8, 7.4, 10, 13.4, 11}}),
            Map.entry("landmarks/depot", new double[][] {{16.5, 4, 8.8, 2, 3, 5}, {9.4, 4, 17.4, 3, 2.6, 11}, {11.6, 4, 17.4, 14, 2.6, 11}, {12.5, 5.6, 4.6, 9, 4.6, 3}}),
            Map.entry("houses/turret_house_rose", new double[][] {{9.4, 4, 9.4, 3, 2.6, 4}, {8.4, 4, 13.4, 4, 2.6, 11}, {9.4, 9, 9.4, 3, 7.6, 4}}),
            Map.entry("houses/cottage_thatch", new double[][] {{2.6, 3, 9.6, 10, 1.6, 7}, {8.8, 2.8, 6.4, 2, 1.6, 6}, {5.4, 7.6, 8.6, 2.5, 6.6, 1.5}}),
            Map.entry("houses/stacks", new double[][] {{5.4, 2.8, 11.4, 1, 1.6, 8}, {15.4, 7.8, 11.4, 10, 6.4, 5}, {8.4, 17.8, 6.6, 3, 16.6, 12}, {15.4, 13.4, 5.4, 11, 11.4, 11}, {5.4, 7.8, 6.4, 1, 6.6, 3}}));
    private static final String ALL = "shops/bakery,civic/fire_station,civic/library,civic/school,civic/clinic,civic/park,landmarks/windmill,landmarks/depot,"
            + "houses/turret_house_rose,houses/turret_house_sage,houses/cottage_thatch,houses/stacks";
    private static final int GROUND = -61, GAP = 3, FROM = 1_000;   // well away from the bunker at spawn

    private record Shot(String name, Vec3 eye, Vec3 look, long time) {}
    private static final List<Shot> SHOTS = new ArrayList<>();
    private static boolean started, placed;
    private static int ticks, age, shot, wait;
    private static long time = 5_000;
    private static String pending;

    private static void add(String name, String view, Vec3 eye, Vec3 look, long at) {
        String views = System.getProperty("heroes.preview.town_buildings.views", "");
        if (views.isEmpty() || List.of(views.split(",")).contains(view)) SHOTS.add(new Shot(name + "-" + view + ".png", eye, look, at));
    }

    private static void lay(ServerLevel level) {
        String asked = System.getProperty("heroes.preview.town_buildings", "");
        int x = FROM;
        List<Shot> after = new ArrayList<>();
        for (String id : (asked.isEmpty() ? ALL : asked).split(",")) {
            Blueprint b = Blueprint.load("town/" + id);
            b.place(level, new BlockPos(x, GROUND, 0), Rotation.NONE);
            String name = id.substring(id.indexOf('/') + 1);
            double w = b.width(), d = b.depth(), h = b.height(), mid = x + w / 2, eye = GROUND + 2.62, far = Math.max(w, h) * 0.85 + 4;
            add(name, "front", new Vec3(mid + 1, eye, -Math.max(9, far * 0.8)), new Vec3(mid, GROUND + h * 0.36, 2), 5_000);
            add(name, "east", new Vec3(mid + far * 0.8, GROUND + h * 0.45 + 2, -far), new Vec3(mid, GROUND + h * 0.38, d * 0.35), 5_000);
            add(name, "west", new Vec3(mid - far * 0.8, GROUND + h * 0.45 + 2, -far), new Vec3(mid, GROUND + h * 0.38, d * 0.35), 5_000);
            add(name, "back", new Vec3(mid + far * 0.7, GROUND + h * 0.6 + 3, d + far), new Vec3(mid, GROUND + h * 0.38, d * 0.6), 5_000);
            add(name, "above", new Vec3(mid + far * 0.5, GROUND + h + far * 0.8, -far * 0.8), new Vec3(mid, GROUND + h * 0.4, d * 0.5), 5_000);
            double[][] rooms = ROOMS.getOrDefault(id, new double[0][]);
            for (int i = 0; i < rooms.length; i++) {
                double[] r = rooms[i];
                add(name + "-" + (i + 1), "room", new Vec3(x + r[0], GROUND + r[1], r[2]), new Vec3(x + r[3], GROUND + r[4], r[5]), 5_000);
            }
            int at = SHOTS.size();
            add(name, "night", new Vec3(mid - far * 0.7, GROUND + 4, -far * 0.9), new Vec3(mid, GROUND + h * 0.36, d * 0.35), 17_500);
            while (SHOTS.size() > at) after.add(SHOTS.removeLast());
            x += b.width() + GAP;
        }
        // The road they face, with a sidewalk on each side.
        for (int i = FROM - 40; i < x + 40; i++) for (int z = -11; z <= -1; z++) {
            Block what = z >= -2 || z <= -10 ? Blocks.SMOOTH_STONE : z == -6 && Math.floorMod(i, 6) < 3 ? Blocks.YELLOW_TERRACOTTA : Blocks.GRAY_CONCRETE;
            level.setBlock(new BlockPos(i, GROUND, z), what.defaultBlockState(), 2);
        }
        for (int i = FROM; i < x; i += 40) add("street-" + (i - FROM) / 40, "street", new Vec3(i - 6, GROUND + 7, -13), new Vec3(i + 26, GROUND + 6, 6), 5_000);
        add("street", "whole", new Vec3((FROM + x) * 0.5, GROUND + 34, -(x - FROM) * 0.42 - 10), new Vec3((FROM + x) * 0.5, GROUND + 5, 4), 5_000);
        SHOTS.addAll(after);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.town_buildings.on")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = true;
            mc.options.gamma().set(0.6);
            mc.options.renderDistance().set(20);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("TownBuildings-" + System.currentTimeMillis(),
                    new LevelSettings("Town buildings", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (++age == 20) server.execute(() -> {
            server.overworld().setDayTime(time);
            server.getPlayerList().getPlayer(id).setGameMode(GameType.SPECTATOR);
            lay(server.overworld());
            placed = true;
        });
        if (age < 60 || !placed || pending != null || wait-- > 0) return;
        if (shot >= SHOTS.size() * 2) { TempestCamera.fix(null, null); PreviewQuiet.quit(); return; }
        Shot s = SHOTS.get(shot / 2);
        if (shot % 2 == 1) { pending = s.name; shot++; return; }
        shot++;
        // Chunks that come into sight are built first, the more of them the further it moved.
        Vec3 was = mc.player.position();
        wait = was.distanceTo(s.eye) > 60 || time != s.time ? 60 : 22;
        time = s.time;
        server.execute(() -> {
            server.overworld().setDayTime(s.time);
            server.getPlayerList().getPlayer(id).teleportTo(server.overworld(), s.eye.x, s.eye.y, s.eye.z, 0, 20);
        });
        TempestCamera.fix(s.eye, s.look);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("TOWN_BUILDING_CAPTURE " + out);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
