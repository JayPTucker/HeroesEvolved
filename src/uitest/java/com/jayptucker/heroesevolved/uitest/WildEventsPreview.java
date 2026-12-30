package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.company.Salvage;
import com.jayptucker.heroesevolved.company.Taken;
import com.jayptucker.heroesevolved.foretold.Foretold;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.travel.Fugitive;
import com.jayptucker.heroesevolved.travel.Party;
import com.jayptucker.heroesevolved.travel.Travellers;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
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
import java.util.function.Consumer;

/**
 * The events out in the wild, photographed from the side: a Company holding camp by day, its cell up close, its
 * floodlights sweeping the night sky and the camp under them; a recovery team coming over the rise to a crater, digging
 * the meteorite out and carrying it away; a fugitive asking what to do (the dialogue box) and the agents coming up the
 * road behind them; and two of Isaac's canvases hung on a wall. Run with
 * {@code ./gradlew runClient --init-script tools/wild-events-preview.init.gradle}; shots land in
 * {@code build/wild-events-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class WildEventsPreview {
    private static final int PHOTOS = 11;
    private static final BlockPos CAMP = new BlockPos(1300, -60, 0), CRATER = new BlockPos(1500, -61, 0);
    private static final int VILLAGE_X = 1700;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static Camp camp;
    private static Salvage salvage;
    private static Fugitive fugitive;
    private static BlockPos bell, wall;
    private static Vec3 road;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.wild"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("WILD_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void camera(Vec3 at, Vec3 look) { TempestCamera.fix(at, look); }

    private static void shot(String name) { pending = "wild-" + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void fly(ServerPlayer p, boolean flying) {
        p.getAbilities().flying = flying;
        p.onUpdateAbilities();
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) { level.setBlockAndUpdate(new BlockPos(x, y, z), state); }

    private static void hold(ServerLevel level, int x, int z, int r) {
        for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++)
            for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) level.setChunkForced(cx, cz, true);
    }

    /** Long grass and flowers scattered round {@code x, z}, so open ground reads as a field. */
    private static void meadow(ServerLevel level, int x, int z, int r, int count, long seed) {
        RandomSource rand = RandomSource.create(seed);
        for (int i = 0; i < count; i++) {
            int px = x + rand.nextInt(2 * r + 1) - r, pz = z + rand.nextInt(2 * r + 1) - r;
            if (!level.getBlockState(new BlockPos(px, -61, pz)).is(Blocks.GRASS_BLOCK) || !level.getBlockState(new BlockPos(px, -60, pz)).isAir()) continue;
            int k = rand.nextInt(10);
            set(level, px, -60, pz, (k == 0 ? Blocks.POPPY : k == 1 ? Blocks.DANDELION : k < 4 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
        }
    }

    /** A plank house with a door, glass windows, a slab roof and a torch, its corner at {@code hx, hz}. */
    private static void house(ServerLevel level, int hx, int hz, boolean doorSouth) {
        for (int dx = 0; dx < 5; dx++) for (int dz = 0; dz < 5; dz++) for (int y = -60; y <= -58; y++) {
            boolean w = dx == 0 || dx == 4 || dz == 0 || dz == 4, corner = (dx == 0 || dx == 4) && (dz == 0 || dz == 4);
            BlockState s = !w ? Blocks.AIR.defaultBlockState() : corner ? Blocks.OAK_LOG.defaultBlockState()
                    : y == -59 && (dx == 2 || dz == 2) ? Blocks.GLASS_PANE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState();
            set(level, hx + dx, y, hz + dz, s);
        }
        int dz = doorSouth ? 4 : 0;
        Direction facing = doorSouth ? Direction.SOUTH : Direction.NORTH;
        set(level, hx + 2, -60, hz + dz, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, hx + 2, -59, hz + dz, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int x = -1; x < 6; x++) for (int z = -1; z < 6; z++)
            set(level, hx + x, -57, hz + z, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
    }

    /** A little village round {@code x, z}: a square with a bell, four houses, still villagers; remembered as a village. */
    private static BlockPos village(ServerLevel level, int x, int z) {
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
            set(level, x + dx, -61, z + dz, ((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
        set(level, x, -60, z, Blocks.COBBLESTONE_WALL.defaultBlockState());
        set(level, x, -59, z, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        int[][] houses = {{-13, -11}, {9, -11}, {-13, 9}, {9, 9}};
        for (int[] h : houses) house(level, x + h[0], z + h[1], h[1] < 0);
        meadow(level, x, z, 36, 220, x * 31L + z);
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            var v = EntityType.VILLAGER.create(level);
            v.moveTo(x + 0.5 + Math.cos(a) * 6, -60, z + 0.5 + Math.sin(a) * 6, (float) Math.toDegrees(a) + 90, 0);
            v.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
            v.setNoAi(true);
            level.addFreshEntity(v);
        }
        BlockPos b = new BlockPos(x, -59, z);
        VillageMemory.of(level, b);
        return b;
    }

    /** A crater round {@code c}: a bowl, a scorched lining and rim, the meteorite in its bottom. */
    private static void crater(ServerLevel level, BlockPos c) {
        RandomSource r = RandomSource.create(5);
        for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > 6.3) continue;
            int depth = (int) Math.round(Math.max(0, 3 - d * 0.55));
            for (int y = 0; y < depth; y++) set(level, c.getX() + dx, c.getY() - y, c.getZ() + dz, Blocks.AIR.defaultBlockState());
            BlockState lining = r.nextInt(3) == 0 ? Blocks.BLACKSTONE.defaultBlockState() : r.nextInt(2) == 0
                    ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            if (d <= 4.8) set(level, c.getX() + dx, c.getY() - depth, c.getZ() + dz, lining);
            else if (r.nextInt(3) == 0) set(level, c.getX() + dx, c.getY() + 1, c.getZ() + dz,
                    (r.nextBoolean() ? Blocks.COBBLESTONE : Blocks.GRAVEL).defaultBlockState());
        }
        int bottom = c.getY() - 3;
        BlockState rock = ModBlocks.HELIXITE_METEORITE.get().defaultBlockState();
        for (int[] o : new int[][] {{0, 0, 0}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 1, 0}, {0, 0, -1}})
            set(level, c.getX() + o[0], bottom + o[1], c.getZ() + o[2], rock);
        set(level, c.getX() + 1, bottom + 1, c.getZ() + 1, Blocks.MAGMA_BLOCK.defaultBlockState());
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
            mc.createWorldOpenFlows().createFreshLevel("Wild-" + System.currentTimeMillis(),
                    new LevelSettings("Wild events preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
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
                move(p, new Vec3(1300.5, -40, -60.5), 0, 20);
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
        Vec3 c = Vec3.atBottomCenterOf(CAMP), site = Vec3.atBottomCenterOf(CRATER).add(0, -2, 0);
        switch (t) {
            // ---- The holding camp ----
            case 0 -> server(mc, p -> {
                mc.options.hideGui = true;
                ServerLevel level = p.serverLevel();
                hold(level, CAMP.getX(), CAMP.getZ(), 48);
                meadow(level, CAMP.getX(), CAMP.getZ(), 30, 260, 3);
                Villager was = EntityType.VILLAGER.create(level);
                was.moveTo(c);
                GiftedVillagers.give(was, ModAbilities.PHASING_ID);
                Taken.Person person = Taken.add(level, was, ModAbilities.PHASING_ID, new BlockPos(1300, -60, 160), "Elmwood");
                camp = Camp.pitch(level, person, CAMP, new Vec3(1300, -60, 130));
                System.out.println("WILD_PREVIEW camp " + (camp != null));
                if (camp == null) PreviewQuiet.report("WILD_PREVIEW FAIL no camp");
            });
            case 50 -> camera(c.add(-17, 7, 19), c.add(0, 1, 0));
            case 54 -> shot("01-camp-day");
            case 60 -> { if (camp != null) camera(Vec3.atBottomCenterOf(camp.gate()).add(-1.2, 1.2, 6.5), c.add(0, 0.8, 0)); }
            case 64 -> shot("02-camp-cell");
            case 70 -> server(mc, p -> {
                p.serverLevel().setDayTime(18_000);
                if (camp == null) return;
                // Its lights go up as the next tick's age passes a multiple of their period.
                int age = Camp.LASTS - camp.left();
                camp.age(Math.floorMod(-age, 200));
            });
            case 112 -> camera(c.add(-50, 6, 56), c.add(0, 26, 0));
            case 116 -> shot("03-camp-night-sky");
            case 122 -> camera(c.add(-15, 5, 17), c.add(0, 1.5, 0));
            case 126 -> shot("04-camp-night");
            case 134 -> server(mc, p -> {
                if (camp != null) Camp.clear();
                p.serverLevel().setDayTime(6_000);
                move(p, new Vec3(1500.5, -40, -45.5), 0, 20);
            });
            // ---- The salvage race ----
            case 150 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                hold(level, CRATER.getX(), CRATER.getZ(), 64);
                meadow(level, CRATER.getX(), CRATER.getZ(), 40, 400, 9);
                crater(level, CRATER);
                salvage = Salvage.start(level, site);
                System.out.println("WILD_PREVIEW salvage " + (salvage != null) + " remaining " + Salvage.remaining(level, site));
                if (salvage == null) PreviewQuiet.report("WILD_PREVIEW FAIL no salvage team");
            });
            case 215 -> camera(site.add(-23, 7, 18), site.add(0, 1, 18));
            case 220 -> shot("05-salvage-coming");
            case 420 -> {
                System.out.println("WILD_PREVIEW salvage stage " + (salvage == null ? null : salvage.stage()));
                // High and back, looking down into the crater past the diggers on its rim.
                camera(site.add(-10, 7.5, 9), site.add(0, -0.5, 0));
            }
            case 424 -> shot("06-salvage-digging");
            case 430 -> server(mc, p -> { if (salvage != null) salvage.hurry(); });
            case 480 -> server(mc, p -> {
                CompanyAgentEntity carrier = salvage == null ? null : salvage.carrier();
                if (carrier == null) return;
                int id = carrier.getId();
                System.out.println("WILD_PREVIEW carrier holds " + carrier.getMainHandItem() + " stage " + salvage.stage());
                mc.execute(() -> {
                    var e = mc.level.getEntity(id);
                    if (e == null) return;
                    Vec3 at = e.position(), side = new Vec3(Math.cos(Math.toRadians(e.getYRot())), 0, Math.sin(Math.toRadians(e.getYRot())));
                    camera(at.add(side.scale(4.5)).add(0, 1.6, 0), at.add(0, 1.0, 0));
                });
            });
            case 484 -> shot("07-salvage-carried");
            case 490 -> server(mc, p -> {
                CompanyOps.callOffAll();
                ServerLevel level = p.serverLevel();
                hold(level, VILLAGE_X, 0, 64);
                bell = village(level, VILLAGE_X, 0);
                road = new Vec3(VILLAGE_X + 0.5, -60, -78.5);
                fly(p, false);
                move(p, new Vec3(VILLAGE_X + 1.5, -60, -70.5), 160, 8);
            });
            // ---- The fugitive ----
            case 500 -> server(mc, p -> {
                TempestCamera.fix(null, null);
                Party party = Travellers.start(p.serverLevel(), Party.Kind.FUGITIVE, road, bell);
                fugitive = party instanceof Fugitive f ? f : null;
                System.out.println("WILD_PREVIEW fugitive " + (fugitive != null));
                if (fugitive == null) PreviewQuiet.report("WILD_PREVIEW FAIL no fugitive");
            });
            case 530 -> server(mc, p -> {
                if (fugitive == null || fugitive.runner() == null) return;
                Vec3 to = fugitive.runner().getEyePosition().subtract(p.getEyePosition());
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
                move(p, p.position(), yaw, pitch);
                mc.options.hideGui = false;
            });
            case 600 -> {
                System.out.println("WILD_PREVIEW dialogue " + mc.screen + " met " + (fugitive == null ? null : fugitive.met()));
                shot("08-fugitive-asks");
            }
            case 606 -> server(mc, p -> {
                mc.options.hideGui = true;
                if (fugitive == null) return;
                fugitive.decide(Fugitive.Choice.FIGHT);
                Dialogue.finish(p);
                fugitive.pursueNow();
                fly(p, true);
                move(p, p.position().add(0, 20, 0), 0, 30);
            });
            case 680 -> server(mc, p -> {
                if (fugitive == null || fugitive.runner() == null) return;
                Vec3 r = fugitive.runner().position(), back = road.subtract(Vec3.atBottomCenterOf(bell)).normalize();
                Vec3 side = new Vec3(-back.z, 0, back.x);
                mc.execute(() -> camera(r.add(back.scale(7)).add(side.scale(13)).add(0, 4, 0), r.add(back.scale(9)).add(0, 1, 0)));
                System.out.println("WILD_PREVIEW pursuit " + (fugitive.pursuit() != null) + " agents "
                        + (fugitive.pursuit() == null ? 0 : fugitive.pursuit().agents().size()));
            });
            case 684 -> shot("09-fugitive-pursued");
            // ---- Isaac's paintings ----
            case 700 -> server(mc, p -> {
                if (fugitive != null && fugitive.pursuit() != null) fugitive.pursuit().cancel();
                Travellers.clearAll();
                ServerLevel level = p.serverLevel();
                hold(level, VILLAGE_X, 0, 128);
                BlockPos found = new BlockPos(VILLAGE_X - 20, -60, 40);
                ItemStack trouble = Foretold.foretell(level, found, level.random, Foretold.Kind.TROUBLE, 1);
                ItemStack meteor = Foretold.foretell(level, found, level.random, Foretold.Kind.METEOR, 1);
                System.out.println("WILD_PREVIEW paintings " + !trouble.isEmpty() + " " + !meteor.isEmpty());
                wall = new BlockPos(VILLAGE_X + 40, -59, 60);
                for (int dx = -2; dx <= 2; dx++) for (int y = -60; y <= -57; y++) set(level, wall.getX() + dx, y, wall.getZ(), Blocks.DARK_OAK_PLANKS.defaultBlockState());
                ItemStack[] art = {trouble, meteor};
                for (int i = 0; i < 2; i++) {
                    if (art[i].isEmpty()) continue;
                    ItemFrame frame = new ItemFrame(level, wall.offset(i * 2 - 1, 0, 1), Direction.SOUTH);
                    frame.setItem(art[i].copy(), false);
                    level.addFreshEntity(frame);
                }
                p.getInventory().add(trouble);
                move(p, Vec3.atBottomCenterOf(wall).add(0, 0, 6), 180, 0);
            });
            case 740 -> camera(Vec3.atCenterOf(wall).add(-1, 0, 1.95), Vec3.atCenterOf(wall).add(-1, 0, 1));
            case 744 -> shot("10-painting-trouble");
            case 750 -> camera(Vec3.atCenterOf(wall).add(1, 0, 1.95), Vec3.atCenterOf(wall).add(1, 0, 1));
            case 754 -> shot("11-painting-meteor");
            case 770 -> {
                System.out.println("WILD_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("WILD_PREVIEW FAIL only " + photos + " photos");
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
            System.out.println("WILD_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("WILD_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
