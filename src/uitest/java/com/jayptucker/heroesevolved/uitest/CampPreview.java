package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.Taken;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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
import java.util.function.Consumer;

/**
 * The Company's holding camp, photographed on rolling ground far from spawn: from the air, down the road to its gate,
 * inside the yard at the pens with the taken in the middle one, past the tents and the command post, from the side where
 * its pad eases into the hills, and at night under its floodlights. Run with
 * {@code ./gradlew runClient --init-script tools/camp-preview.init.gradle}; shots land in
 * {@code build/camp-preview/screenshots/}. It also prints {@code CAMP_PREVIEW} lines: what was placed, and the camp packing
 * up leaving the hills as they were.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CampPreview {
    private static final int PHOTOS = 10;
    private static final int X = 2400, Z = 0, FLAT = -61;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static Camp camp;
    private static BlockPos ground;
    private static java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> before;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.camp"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("CAMP_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void camera(Vec3 at, Vec3 look) { TempestCamera.fix(at, look); }

    private static void shot(String name) { pending = "camp-" + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, 0, 30);
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Ground height over the flat world's grass (0 to 4): two low hills and a dip, so the camp has something to level. */
    private static int rise(int x, int z) {
        double dx = x - X, dz = z - Z;
        double h = 2.2 * Math.exp(-((dx - 14) * (dx - 14) + (dz + 10) * (dz + 10)) / 260.0)
                + 3.4 * Math.exp(-((dx + 26) * (dx + 26) + (dz - 6) * (dz - 6)) / 300.0)
                + 1.3 * Math.sin(dx / 9.0) * Math.cos(dz / 11.0) + 1.6
                - 1.4 * Math.exp(-((dx - 4) * (dx - 4) + (dz - 22) * (dz - 22)) / 120.0);
        return Mth.clamp((int) Math.round(h), 0, 6);
    }

    /** Whether a tree at bearing {@code a}, {@code d} from the middle, would stand in front of a camera outside the fence. */
    private static boolean inView(double a, double d) {
        // East (the side shot), north-west (the tents), south-west (the night shots).
        double[] bearings = {Math.atan2(6, 36), Math.atan2(-25, -24), Math.atan2(54, -46), Math.atan2(26, -22)};
        for (double b : bearings) {
            double off = Math.abs(Math.atan2(Math.sin(a - b), Math.cos(a - b)));
            if (off < 0.3 && d < 75) return true;
        }
        return false;
    }

    /** Rolls the land round the camp, then grass, flowers and trees on it. */
    private static void land(ServerLevel level) {
        int r = 70;
        RandomSource rand = RandomSource.create(41);
        for (int x = X - r; x <= X + r; x++)
            for (int z = Z - r; z <= Z + r; z++) {
                int h = rise(x, z);
                for (int y = 0; y < h; y++) level.setBlock(new BlockPos(x, FLAT + y, z), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x, FLAT + h, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                BlockPos above = new BlockPos(x, FLAT + h + 1, z);
                int k = rand.nextInt(100);
                if (k < 22) level.setBlock(above, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                else if (k < 25) {
                    level.setBlock(above, Blocks.TALL_GRASS.defaultBlockState(), 2);
                    level.setBlock(above.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
                } else if (k < 27) level.setBlock(above, Blocks.FERN.defaultBlockState(), 2);
                else if (k == 27) level.setBlock(above, Blocks.POPPY.defaultBlockState(), 2);
                else if (k == 28) level.setBlock(above, Blocks.DANDELION.defaultBlockState(), 2);
                else if (k == 29) level.setBlock(above, Blocks.CORNFLOWER.defaultBlockState(), 2);
            }
        var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        int planted = 0;
        for (int i = 0; i < 600 && planted < 46; i++) {
            double a = rand.nextDouble() * Math.PI * 2, d = 25 + rand.nextDouble() * 40;
            // Leave the road in from the south open, and the lines of the cameras outside the fence.
            if (Math.abs(Math.sin(a) - 1) < 0.08 || inView(a, d)) continue;
            int tx = X + (int) Math.round(Math.cos(a) * d), tz = Z + (int) Math.round(Math.sin(a) * d);
            BlockPos at = new BlockPos(tx, FLAT + rise(tx, tz) + 1, tz);
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            float roll = rand.nextFloat();
            var key = roll < 0.55F ? TreeFeatures.OAK : roll < 0.85F ? TreeFeatures.BIRCH : TreeFeatures.FANCY_OAK;
            if (features.getHolderOrThrow(key).value().place(level, level.getChunkSource().getGenerator(), rand, at)) planted++;
        }
        System.out.println("CAMP_PREVIEW trees " + planted);
    }

    private static java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> snapshot(ServerLevel level) {
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> out = new java.util.HashMap<>();
        int r = Camp.R + 6;
        for (BlockPos b : BlockPos.betweenClosed(ground.offset(-r, -6, -r), ground.offset(r, 14, r)))
            out.put(b.immutable(), level.getBlockState(b));
        return out;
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
            mc.createWorldOpenFlows().createFreshLevel("Camp-" + System.currentTimeMillis(),
                    new LevelSettings("Camp preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                CompanyAttention.file(p);
                move(p, new Vec3(X + 0.5, -20, Z - 60.5));
            });
            return;
        }
        // Only what this preview starts: the Company never acts on its own here.
        if (age == 112) server(mc, p -> {
            try {
                var f = CompanyAttention.File.class.getDeclaredField("nextOp");
                f.setAccessible(true);
                f.setLong(CompanyAttention.file(p), Long.MAX_VALUE / 4);
            } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
        });
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 160);
    }

    private static void script(Minecraft mc, int t) {
        Vec3 c = ground == null ? Vec3.ZERO : Vec3.atBottomCenterOf(ground);
        switch (t) {
            case 0 -> server(mc, p -> {
                mc.options.hideGui = true;
                ServerLevel level = p.serverLevel();
                for (int cx = (X - 80) >> 4; cx <= (X + 80) >> 4; cx++)
                    for (int cz = (Z - 80) >> 4; cz <= (Z + 80) >> 4; cz++) level.setChunkForced(cx, cz, true);
            });
            case 20 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                land(level);
                ground = new BlockPos(X, FLAT + rise(X, Z) + 1, Z);
                // Up out of the new hills (a player standing on the flat world is under them now), out of every shot.
                p.getAbilities().flying = true; p.onUpdateAbilities();
                move(p, new Vec3(X + 0.5, 40, Z - 120.5));
            });
            case 40 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                before = snapshot(level);
                Villager was = EntityType.VILLAGER.create(level);
                was.moveTo(Vec3.atBottomCenterOf(ground));
                GiftedVillagers.give(was, ModAbilities.PHASING_ID);
                Taken.Person person = Taken.add(level, was, ModAbilities.PHASING_ID, ground.offset(0, 0, 200), "Elmwood");
                camp = Camp.pitch(level, person, ground, Vec3.atBottomCenterOf(ground).add(0, 0, 130));
                System.out.println("CAMP_PREVIEW camp " + (camp != null) + " at " + ground);
                if (camp == null) PreviewQuiet.report("CAMP_PREVIEW FAIL no camp");
            });
            // Day: from the air, the whole compound against the hills.
            case 100 -> camera(c.add(30, 30, 38), c.add(0, -1, 0));
            case 104 -> shot("01-day-air");
            case 110 -> camera(c.add(-4, 52, 14), c.add(0, 0, 1));
            case 114 -> shot("02-day-above");
            // Down the road to the gate, at eye height.
            case 120 -> camera(c.add(1.5, 2.2, 27), c.add(0, 2.2, 0));
            case 124 -> shot("03-day-road");
            // Inside the yard: the pens, the Suppressor at the cell, the taken behind the bars.
            case 130 -> camera(c.add(-1.5, 2.2, 10.5), c.add(0, 1.4, 0));
            case 134 -> shot("04-day-pens");
            // From the north-west: the tents, the command post and its mast over the fence.
            case 140 -> camera(c.add(-24, 7, -25), c.add(0, 2, -6));
            case 144 -> shot("05-day-tents");
            // The command post from the side strip: its front, the sign, the generator.
            case 150 -> camera(c.add(10.5, 2.6, -1.0), c.add(6.5, 2.7, -8));
            case 154 -> shot("06-day-command-post");
            // From the east, low: how the pad eases into the land.
            case 160 -> camera(c.add(36, 4, 6), c.add(0, 1, 0));
            case 164 -> shot("07-day-side");
            case 170 -> server(mc, p -> {
                p.serverLevel().setDayTime(18_000);
                if (camp == null) return;
                // Its lights go up as the next tick's age passes a multiple of their period.
                int left = Camp.LASTS - camp.left();
                camp.age(Math.floorMod(-left, 200));
            });
            case 214 -> camera(c.add(-46, 7, 54), c.add(0, 22, 0));
            case 218 -> shot("08-night-sky");
            case 224 -> camera(c.add(-22, 9, 26), c.add(0, 1, 0));
            case 228 -> shot("09-night-wide");
            // The lit yard from the road: the pens, the lamps, the watchtower.
            case 234 -> camera(c.add(1.5, 2.2, 11.5), c.add(-4, 2, 2));
            case 238 -> shot("10-night-yard");
            case 244 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                level.setDayTime(6_000);
                if (camp != null) camp.age(Camp.LASTS);
            });
            case 250 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                int changed = 0;
                StringBuilder first = new StringBuilder();
                for (var e : before.entrySet()) {
                    var now = level.getBlockState(e.getKey());
                    if (now.equals(e.getValue())) continue;
                    if (changed++ < 6) first.append(' ').append(e.getKey().toShortString()).append(' ').append(e.getValue()).append("->").append(now);
                }
                System.out.println("CAMP_PREVIEW struck " + (camp != null && camp.over()) + ", changed blocks " + changed + first);
                if (changed > 0) PreviewQuiet.report("CAMP_PREVIEW FAIL " + changed + " blocks not put back:" + first);
            });
            case 260 -> {
                System.out.println("CAMP_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("CAMP_PREVIEW FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("CAMP_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("CAMP_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
