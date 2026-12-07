package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyGeometry;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.company.Flashbang;
import com.jayptucker.heroesevolved.company.Raid;
import com.jayptucker.heroesevolved.company.RaidPylons;
import com.jayptucker.heroesevolved.company.RaidTactics;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The combat raid, photographed from the side: the first wave down behind walls and hay, a rifleman up to shoot, the raid
 * bar and the quiet between waves, a field tech kneeling with the pylon's ring filling round him and then its field, a
 * breacher's flashbang hissing inside its ring and going off, and the last wave with the Suppressor. Run with
 * {@code ./gradlew runClient --init-script tools/raid-preview.init.gradle}; shots land in
 * {@code build/raid-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class RaidPreview {
    private static final int PHOTOS = 10;
    /** The house's middle; its door on the south wall at z + 3; the player just outside it. */
    private static final BlockPos HOME = new BlockPos(1400, -60, 0);
    private static final BlockPos BED = HOME.offset(-2, 0, -1), DOOR = HOME.offset(0, 0, 3);
    private static final Vec3 STAND = Vec3.atBottomCenterOf(HOME.offset(0, 0, 5));
    private static boolean started;
    private static int ticks, age, photos, step, stepAge;
    private static String pending;
    private static volatile Raid raid;
    private static volatile CompanyAgentEntity subject;
    private static volatile BlockPos pylon;
    private static volatile Flashbang bang;
    private static final List<Step> steps = new ArrayList<>();

    private record Step(String what, int delay, int timeout, BooleanSupplier ready, Runnable act) {}

    private static boolean on() { return Boolean.getBoolean("heroes.preview.raid"); }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("RAID_PREVIEW FAIL step " + step + ": " + error); error.printStackTrace(); }
        });
    }

    private static void then(String what, int wait, int timeout, BooleanSupplier ready, Runnable act) {
        steps.add(new Step(what, wait, timeout, ready, act));
    }

    private static void then(String what, int wait, Runnable act) { then(what, wait, 400, () -> true, act); }

    private static void shot(String name) { pending = "raid-" + name + ".png"; }

    private static void set(ServerLevel level, BlockPos at, BlockState state) { level.setBlockAndUpdate(at, state); }

    /** {@code length} blocks of {@code block}, {@code height} high, from {@code from} along {@code dir}. */
    private static void wall(ServerLevel level, BlockPos from, Direction dir, int length, int height, BlockState block) {
        for (int i = 0; i < length; i++) for (int y = 0; y < height; y++) set(level, from.relative(dir, i).above(y), block);
    }

    /** A plank house with a door south, and cover round it on every side: walls, hay, a log pile, a fence. */
    private static void scene(ServerLevel level) {
        for (int cx = (HOME.getX() - 48) >> 4; cx <= (HOME.getX() + 48) >> 4; cx++)
            for (int cz = (HOME.getZ() - 48) >> 4; cz <= (HOME.getZ() + 48) >> 4; cz++) level.setChunkForced(cx, cz, true);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int y = 0; y <= 2; y++) {
            boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3, corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
            set(level, HOME.offset(dx, y, dz), !edge ? Blocks.AIR.defaultBlockState() : corner ? Blocks.SPRUCE_LOG.defaultBlockState()
                    : y == 1 && (Math.abs(dx) == 1 || Math.abs(dz) == 1) ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            set(level, HOME.offset(dx, 3, dz), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        set(level, DOOR, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, DOOR.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(level, BED, bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(level, BED.north(), bed.setValue(BedBlock.PART, BedPart.HEAD));
        BlockState stone = Blocks.COBBLESTONE.defaultBlockState(), hay = Blocks.HAY_BLOCK.defaultBlockState(),
                bricks = Blocks.STONE_BRICKS.defaultBlockState(), log = Blocks.OAK_LOG.defaultBlockState(),
                low = Blocks.COBBLESTONE_WALL.defaultBlockState(), fence = Blocks.OAK_FENCE.defaultBlockState();
        // South, where they come from first: a broken wall, hay, a low wall.
        wall(level, HOME.offset(-6, 0, 13), Direction.EAST, 4, 2, stone);
        wall(level, HOME.offset(2, 0, 14), Direction.EAST, 3, 2, hay);
        wall(level, HOME.offset(-2, 0, 18), Direction.EAST, 4, 1, low);
        // East and west: a log pile, a fence, a stone-brick wall.
        wall(level, HOME.offset(13, 0, -2), Direction.SOUTH, 4, 2, log);
        wall(level, HOME.offset(12, 0, 5), Direction.SOUTH, 4, 1, fence);
        wall(level, HOME.offset(-13, 0, -1), Direction.SOUTH, 4, 2, bricks);
        wall(level, HOME.offset(-12, 0, 6), Direction.SOUTH, 3, 2, hay);
        // North, behind the house.
        wall(level, HOME.offset(-2, 0, -13), Direction.EAST, 4, 2, hay);
    }

    /** A camera beside {@code at}, square to the line from the player, {@code side} out and {@code up} high. */
    private static void beside(Vec3 at, double side, double back, double up) {
        Vec3 from = new Vec3(at.x - STAND.x, 0, at.z - STAND.z).normalize(), perp = new Vec3(-from.z, 0, from.x);
        TempestCamera.fix(at.add(perp.scale(side)).add(from.scale(back)).add(0, up, 0), at.add(0, .7, 0).subtract(from.scale(1.2)));
    }

    private static CompanyAgentEntity find(java.util.function.Predicate<CompanyAgentEntity> which) {
        if (raid == null) return null;
        for (CompanyAgentEntity a : raid.agents()) if (a.isAlive() && which.test(a)) return a;
        return null;
    }

    private static int down() {
        int n = 0;
        if (raid != null) for (CompanyAgentEntity a : raid.agents()) if (a.isAlive() && a.cover() == RaidTactics.Phase.DOWN) n++;
        return n;
    }

    private static void killWave() {
        server(p -> { for (CompanyAgentEntity a : raid.agents()) if (a.isAlive()) a.hurt(p.damageSources().playerAttack(p), 1000); });
    }

    private static void script() {
        then("scene", 0, () -> server(p -> {
            ServerLevel level = p.serverLevel();
            scene(level);
            p.setRespawnPosition(Level.OVERWORLD, BED, 0, true, false);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
            PlayerPowerSyncService.sync(p);
            CompanyAttention.set(p, 90);
            p.teleportTo(level, STAND.x, STAND.y, STAND.z, 180, 0);
        }));
        then("raid", 30, () -> server(p -> {
            raid = Raid.start(p.serverLevel(), p, BED, Vec3.atBottomCenterOf(HOME.offset(1, 0, 30)));
            if (raid == null) { PreviewQuiet.report("RAID_PREVIEW FAIL no raid"); return; }
            raid.now();
        }));
        // ---- Wave one: down behind cover, then up to shoot ----
        then("into cover", 40, 900, () -> down() >= 2, () -> {
            subject = find(a -> a.cover() == RaidTactics.Phase.DOWN);
            beside(subject.coverSpot().at(), 4.5, 3.5, 2.2);
        });
        then("shot cover", 4, () -> shot("01-wave-one-in-cover"));
        then("up to shoot", 2, 600, () -> find(a -> a.cover() == RaidTactics.Phase.UP && a.aiming()) != null, () -> {
            CompanyAgentEntity a = find(x -> x.cover() == RaidTactics.Phase.UP && x.aiming());
            beside(a.position(), 4, 2.5, 1.8);
        });
        then("shot peek", 2, () -> shot("02-up-to-shoot"));
        then("the bar", 4, () -> {
            Minecraft.getInstance().options.hideGui = false;
            TempestCamera.fix(STAND.add(-3, 3.5, -4), STAND.add(0, 0, 12));
        });
        then("shot bar", 6, () -> shot("03-raid-bar"));
        then("wave one down", 2, RaidPreview::killWave);
        then("shot lull", 30, () -> shot("04-quiet-between-waves"));
        // ---- Wave two: the field tech's pylon ----
        then("wave two", 2, () -> {
            Minecraft.getInstance().options.hideGui = true;
            server(p -> System.out.println("RAID_PREVIEW " + raid.nextWave()));
        });
        then("kneeling", 20, 900, () -> find(a -> a.placing() != null) != null, () -> {
            CompanyAgentEntity tech = find(a -> a.placing() != null);
            if (tech == null) { PreviewQuiet.report("RAID_PREVIEW FAIL the field tech never knelt"); return; }
            pylon = tech.placing();
            Vec3 c = Vec3.atBottomCenterOf(pylon);
            TempestCamera.fix(c.add(9, 9, 9), c);
        });
        then("shot kneel", 26, () -> shot("05-pylon-kneel"));
        then("the field", 2, 300, () -> pylon != null && Minecraft.getInstance().level.getBlockState(pylon)
                .is(com.jayptucker.heroesevolved.registry.ModBlocks.ABILITY_DAMPENER.get()), () -> {
            if (pylon == null) return;
            Vec3 c = Vec3.atBottomCenterOf(pylon);
            TempestCamera.fix(c.add(10, 6, 12), c.add(0, 1, 0));
        });
        then("shot field", 30, () -> shot("06-pylon-field"));
        then("field check", 2, () -> server(p -> {
            boolean live = pylon != null && p.serverLevel().getBlockEntity(pylon) instanceof AbilityDampenerBlockEntity f && f.live() && f.company();
            System.out.println("RAID_PREVIEW pylon live " + live + " owned " + RaidPylons.of(raid));
            if (!live) PreviewQuiet.report("RAID_PREVIEW FAIL the pylon's field is not up");
        }));
        // ---- Wave three: a breacher's flashbang ----
        then("wave three", 2, () -> server(p -> System.out.println("RAID_PREVIEW " + raid.nextWave())));
        then("throw", 10, () -> server(p -> {
            CompanyAgentEntity breacher = find(a -> a.kit() == CompanyAgentEntity.Kit.BREACHER);
            if (breacher == null) { PreviewQuiet.report("RAID_PREVIEW FAIL no breacher"); return; }
            Vec3 to = STAND.add(5, 0, 6);
            breacher.teleportTo(to.x + 3, to.y, to.z + 9);
            bang = Flashbang.toss(p.serverLevel(), breacher, to);
            if (bang == null) PreviewQuiet.report("RAID_PREVIEW FAIL no flashbang");
            Vec3 c = to;
            Minecraft.getInstance().execute(() -> TempestCamera.fix(c.add(-6, 3.5, 6), c));
        }));
        then("shot ring", CompanyGeometry.BANG_FLIGHT + 14, () -> shot("07-flashbang-ring"));
        then("shot bang", CompanyGeometry.BANG_FUSE - CompanyGeometry.BANG_FLIGHT - 14, 100, () -> bang != null && bang.gone(),
                () -> shot("08-flashbang"));
        // ---- The last wave ----
        then("last wave", 20, () -> server(p -> {
            raid.lastWave();
            System.out.println("RAID_PREVIEW last wave " + raid.wave() + " suppressor " + (raid.suppressor() != null));
        }));
        then("coming", 50, 300, () -> raid.suppressor() != null, () -> beside(raid.suppressor().position(), 6, -1, 2));
        then("shot last", 3, () -> shot("09-last-wave"));
        then("over", 2, () -> server(p -> {
            System.out.println("RAID_PREVIEW " + raid.describe());
            CompanyOps.callOffAll();
        }));
        then("shot cleared", 20, () -> {
            if (pylon == null) return;
            Vec3 c = Vec3.atBottomCenterOf(pylon);
            TempestCamera.fix(c.add(10, 6, 12), c.add(0, 1, 0));
        });
        then("shot gone", 6, () -> shot("10-pylon-gone"));
        then("done", 8, () -> {
            boolean gone = pylon != null && Minecraft.getInstance().level.getBlockState(pylon).isAir();
            if (!gone) PreviewQuiet.report("RAID_PREVIEW FAIL the pylon stayed after the raid");
            System.out.println("RAID_PREVIEW_RESULT " + (photos >= PHOTOS && gone ? "PASS" : "FAIL") + ": " + photos + " photos");
            if (photos < PHOTOS) PreviewQuiet.report("RAID_PREVIEW FAIL only " + photos + " photos");
            PreviewQuiet.quit();
        });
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
            mc.createWorldOpenFlows().createFreshLevel("Raid-" + System.currentTimeMillis(),
                    new LevelSettings("Raid preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(PrologueService::skip); return; }
        if (age == 110) {
            server(p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(5_000);
                level.setWeatherParameters(24000, 0, false, false);
            });
            mc.options.hideGui = true;
            script();
            return;
        }
        if (age < 160 || step >= steps.size()) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        Step s = steps.get(step);
        stepAge++;
        boolean ready;
        try { ready = stepAge >= s.delay() && s.ready().getAsBoolean(); }
        catch (RuntimeException ex) { ready = false; }
        if (ready) {
            s.act().run();
            step++;
            stepAge = 0;
        } else if (stepAge > s.timeout()) {
            PreviewQuiet.report("RAID_PREVIEW FAIL timed out at '" + s.what() + "'");
            try { s.act().run(); } catch (RuntimeException ex) { PreviewQuiet.report("RAID_PREVIEW FAIL " + s.what() + ": " + ex); }
            step++;
            stepAge = 0;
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
            System.out.println("RAID_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("RAID_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
