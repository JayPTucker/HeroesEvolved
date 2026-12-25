package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.helix.HelixMachines;
import com.jayptucker.heroesevolved.helix.MeteorDeflector;
import com.jayptucker.heroesevolved.ore.Flasks;
import com.jayptucker.heroesevolved.ore.HiddenCacheBlock;
import com.jayptucker.heroesevolved.ore.OreArmorItem;
import com.jayptucker.heroesevolved.ore.OreGear;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The new world's ores and what is made of them, in the real game: the four in their own rock by day and in the dark, the four
 * armour sets worn and on stands, a Daylight Lamp at midnight and One-Way Glass from both sides, a Sky Shield's bubble at noon and
 * at night, a throw off a row of Launch Pads (measured), the four flasks breaking at noon and at night among real foes, a chest before and
 * after its panel, and every icon. {@code -Ponly=} takes some of them. Shots go to {@code build/new-ores-preview/screenshots/}.
 *
 * <pre>./gradlew runClient --init-script tools/new-ores-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NewOresPreview {
    private static final int Y = -60;
    /** The middle of the stage in use: each part has its own, far enough off that none shows in another's. */
    private static Vec3 stage = new Vec3(150.5, Y, 150.5);
    private static boolean started;
    private static int startup, age, due, photos;
    private static String capture;
    private static final List<Runnable> STEPS = new ArrayList<>();
    private static final List<Integer> WAITS = new ArrayList<>();
    private static final List<Entity> PROPS = new ArrayList<>();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.newores"); }
    private static boolean wants(String part) { String only = System.getProperty("heroes.preview.newores.only"); return only == null || List.of(only.split(",")).contains(part); }
    private static void log(String what) { System.out.println("NEW_ORES " + what); }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); } catch (Throwable t) { PreviewQuiet.report("NEW_ORES FAIL: a step threw " + t); t.printStackTrace(); }
        });
    }

    // ------------------------------------------------------------------ the script's words

    private static void step(int after, Runnable run) { STEPS.add(run); WAITS.add(after); }
    private static void act(int after, Consumer<ServerPlayer> action) { step(after, () -> server(action)); }
    /** The camera at {@code from}, looking at {@code to}, both from the middle of the stage. */
    private static void look(double x, double y, double z, double tx, double ty, double tz) {
        step(1, () -> {
            var mc = Minecraft.getInstance();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            TempestCamera.fix(stage.add(x, y, z), stage.add(tx, ty, tz));
        });
    }
    private static void shoot(int after, String name) { step(after, () -> capture = name + ".png"); step(1, () -> { }); }
    /** (The clock reaches the client once a second.) */
    private static void hour(int time) { act(1, p -> p.server.overworld().setDayTime(time)); step(24, () -> { }); }

    /** A new stage {@code n}, clean grass, the player off to one side of it. */
    private static void stage(int n) {
        step(1, () -> { stage = new Vec3(150.5 + 220 * n, Y, 150.5); Minecraft.getInstance().setScreen(null); });
        act(1, p -> {
            PROPS.forEach(Entity::discard);
            PROPS.clear();
            p.setHealth(p.getMaxHealth());
            bare(p);
            p.getInventory().clearContent();
            p.teleportTo(p.server.overworld(), stage.x, stage.y, stage.z, 0, 0);
        });
        step(30, () -> { });
    }

    private static ServerLevel world(ServerPlayer p) { return p.server.overworld(); }
    private static BlockPos block(int x, int y, int z) { return BlockPos.containing(stage.x + x, Y + y, stage.z + z); }
    private static void put(ServerPlayer p, int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) { world(p).setBlockAndUpdate(block(x, y, z), state); }
    private static void put(ServerPlayer p, int x, int y, int z, Block block) { put(p, x, y, z, block.defaultBlockState()); }

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static void bare(LivingEntity e) { for (EquipmentSlot slot : SLOTS) e.setItemSlot(slot, ItemStack.EMPTY); }
    private static void wear(LivingEntity e, List<DeferredItem<OreArmorItem>> set) { for (int i = 0; i < 4; i++) e.setItemSlot(SLOTS[i], new ItemStack(set.get(i).get())); }

    private static ArmorStand stand(ServerPlayer p, double x, double z, float yaw, List<DeferredItem<OreArmorItem>> set) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, world(p));
        stand.moveTo(stage.x + x, Y, stage.z + z, yaw, 0);
        stand.setShowArms(true);
        wear(stand, set);
        world(p).addFreshEntity(stand);
        PROPS.add(stand);
        return stand;
    }

    private static Mob foe(ServerPlayer p, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = type.create(world(p));
        mob.moveTo(stage.x + x, Y + y, stage.z + z, 180, 0);
        mob.setPersistenceRequired();
        world(p).addFreshEntity(mob);
        PROPS.add(mob);
        return mob;
    }

    // ------------------------------------------------------------------ the script

    private static void script() {
        if (wants("wall")) wall();
        if (wants("sets")) sets();
        if (wants("lamp")) lamp();
        if (wants("shield")) shield();
        if (wants("pads")) pads();
        if (wants("flasks")) flasks();
        if (wants("cache")) cache();
        if (wants("icons")) icons();
        if (wants("totality")) totality();
        if (wants("ring")) ring();
    }

    /**
     * A ring of fire and what it leaves: the calendar that says it is coming, its light closing on somebody, Helixite soaking it up, bare
     * eyes on the sun as this screen draws it (with a pack too), the block, the core, and the armour's own by day and by night.
     */
    private static void ring() {
        stage(19);
        hour(6000);
        act(1, p -> {
            var old = com.jayptucker.heroesevolved.data.EclipseSky.OLD;
            // (A world's first is never a ring: one has been.)
            com.jayptucker.heroesevolved.events.EclipseService.beginTotality(p.server, old);
            com.jayptucker.heroesevolved.events.EclipseService.end(p.server, old);
            log("next: " + com.jayptucker.heroesevolved.events.EclipseService.setNextRing(p.server, old, true));
            for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) put(p, x, y, 6, Blocks.SPRUCE_PLANKS);
            put(p, 0, 1, 5, com.jayptucker.heroesevolved.registry.ModBlocks.ECLIPSE_CALENDAR.get().defaultBlockState()
                    .setValue(com.jayptucker.heroesevolved.events.EclipseCalendarBlock.FACING, net.minecraft.core.Direction.NORTH));
            Block[] row = {com.jayptucker.heroesevolved.helix.HelixItems.HELIXITE_BLOCK.get(), com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSED_HELIXITE.get(), com.jayptucker.heroesevolved.helix.HelixItems.RINGFIRE_HELIXITE.get()};
            for (int i = 0; i < 3; i++) put(p, 6 - i * 2, 0, 3, row[i]);
            for (int i = 0; i < 3; i++) put(p, -4 - i * 2, 0, 3 + i % 2, row[0]);
            p.teleportTo(world(p), stage.x, Y, stage.z, 0, 0);
        });
        look(.5, 1.7, 3.4, .5, 1.5, 5.9);
        shoot(30, "k1-calendar");
        look(4, 1.7, -.6, 4, .5, 3);
        shoot(6, "k2-blocks");
        act(1, p -> com.jayptucker.heroesevolved.events.EclipseService.beginRing(p.server, com.jayptucker.heroesevolved.data.EclipseSky.OLD));
        look(-6, 2.2, -4, -5.5, 1.6, 3.4);
        shoot(80, "k3-soaking");
        look(2.6, 2, 3.4, 0, .9, 0);
        act(20, p -> { p.removeAllEffects(); com.jayptucker.heroesevolved.events.Ringlight.light(p, 200); });
        shoot(4, "k4-lit-a");
        shoot(3, "k4-lit-b");
        shoot(4, "k4-lit-c");
        shoot(5, "k4-lit-d");
        shoot(4, "k4-lit-e");
        // Bare eyes on it, where this screen has it.
        step(1, () -> {
            var mc = Minecraft.getInstance();
            TempestCamera.fix(null, null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            var sun = new org.joml.Vector3f(0, 1, 0).rotateX(mc.level.getTimeOfDay(1) * net.minecraft.util.Mth.TWO_PI)
                    .rotateZ(com.jayptucker.heroesevolved.compat.iris.IrisLink.sunPathRotation() * net.minecraft.util.Mth.DEG_TO_RAD).rotateY(-net.minecraft.util.Mth.HALF_PI);
            float yaw = (float) Math.toDegrees(Math.atan2(-sun.x, sun.z)), pitch = (float) -Math.toDegrees(Math.asin(sun.y));
            mc.player.setYRot(yaw); mc.player.setXRot(pitch); mc.player.setYHeadRot(yaw);
            log("sun at " + yaw + ", " + pitch);
        });
        act(6, p -> {
            boolean hurts = com.jayptucker.heroesevolved.helix.EclipseGlasses.exposed(p);
            log("bare eyes on the sun this screen draws " + (hurts ? "PASS" : "FAIL"));
            if (!hurts) PreviewQuiet.report("NEW_ORES FAIL: looking straight at the sun this screen draws doesn't hurt");
        });
        shoot(1, "k5-staring");
        shoot(45, "k5-blinded");
        act(60, p -> { com.jayptucker.heroesevolved.events.EclipseService.end(p.server, com.jayptucker.heroesevolved.data.EclipseSky.OLD); p.removeAllEffects(); com.jayptucker.heroesevolved.events.Ringlight.light(p, 400); });
        act(1, p -> {
            p.getInventory().clearContent();
            p.getInventory().setItem(9, new ItemStack(com.jayptucker.heroesevolved.helix.HelixItems.HELIXITE_BLOCK.get()));
            p.getInventory().setItem(10, new ItemStack(com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSED_HELIXITE.get()));
            p.getInventory().setItem(11, new ItemStack(com.jayptucker.heroesevolved.helix.HelixItems.RINGFIRE_HELIXITE.get()));
            p.getInventory().setItem(12, new ItemStack(OreItems.RINGFIRE_CORE.get()));
            p.getInventory().setItem(13, new ItemStack(OreItems.DAYGLASS_CORE.get()));
        });
        step(6, () -> { var mc = Minecraft.getInstance(); mc.options.hideGui = false; mc.setScreen(new InventoryScreen(mc.player)); });
        shoot(8, "k6-icons");
        step(1, () -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.hideGui = true; });
        for (boolean night : new boolean[] {false, true}) {
            stage(night ? 21 : 20);
            hour(night ? 18000 : 6000);
            String name = night ? "kn-" : "kd-";
            act(1, p -> {
                for (int x = 10; x < 14; x++) for (int y = 0; y < 3; y++) put(p, x, y, -4, Blocks.STONE_BRICKS);
                p.removeAllEffects();
                var set = List.of(com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_HELM, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_CUIRASS,
                        com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_GREAVES, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_SABATONS);
                for (int i = 0; i < 4; i++) p.setItemSlot(SLOTS[i], com.jayptucker.heroesevolved.helix.EclipseArmour.charged(set.get(i).get()));
                p.getItemBySlot(EquipmentSlot.CHEST).set(OreItems.CORE.get(), com.jayptucker.heroesevolved.ore.Gift.RINGFIRE);
            });
            look(9, 13, -24, 0, 0, 1);
            act(20, com.jayptucker.heroesevolved.helix.Totality::toggle);
            shoot(9, name + "1-runs-out");
            shoot(30, name + "2-whole");
            step(1, () -> { var me = Minecraft.getInstance().player; me.yBodyRot = me.yBodyRotO = me.yHeadRot = me.yHeadRotO = 0; });
            look(1.2, 1.9, -4.2, 0, 1.2, 2);
            shoot(4, name + "3-behind");
            look(-2, 1.6, 4.4, 0, 1.1, 0);
            shoot(4, name + "4-front");
            step(1, () -> { TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); Minecraft.getInstance().options.hideGui = false; });
            shoot(10, name + "5-screen");
            step(1, () -> Minecraft.getInstance().options.hideGui = true);
            look(3.2, 2.1, -4.6, 0, 1.2, 2);
            act(1, com.jayptucker.heroesevolved.helix.Totality::toggle);
            shoot(5, name + "6-ends");
            step(30, () -> { });
        }
    }

    /** Eclipse armour's Totality (helix/Totality) coming on, whole, from behind, from inside and going, with two gifted foes in it and one out. */
    private static void totality() {
        for (boolean night : new boolean[] {false, true}) {
            stage(night ? 18 : 17);
            hour(night ? 18000 : 6000);
            String name = night ? "jn-" : "jd-";
            act(1, p -> {
                for (int[] at : new int[][] {{7, 6}, {-9, 3}, {-6, -9}}) {
                    for (int y = 0; y < 4; y++) put(p, at[0], y, at[1], Blocks.OAK_LOG);
                    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 3; y < 6; y++)
                        if (Math.abs(x) + Math.abs(z) + (y - 3) < 5 && (x != 0 || z != 0 || y > 3)) put(p, at[0] + x, y, at[1] + z, Blocks.OAK_LEAVES);
                }
                for (int x = 10; x < 14; x++) for (int y = 0; y < 3; y++) put(p, x, y, -4, Blocks.STONE_BRICKS);
                for (int i = 0; i < 3; i++) {
                    Mob mob = foe(p, i == 1 ? EntityType.VINDICATOR : EntityType.PILLAGER, i == 0 ? 4 : i == 1 ? -4 : 0, 0, i == 2 ? 21 : 6);
                    com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(mob, i == 1 ? com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID
                            : com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID, com.jayptucker.heroesevolved.gifted.Rarity.RARE, true, com.jayptucker.heroesevolved.gifted.Gift.Origin.WILD, null, null);
                    mob.setNoAi(true);
                }
                p.teleportTo(world(p), stage.x, Y, stage.z, 0, 0);
                var set = List.of(com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_HELM, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_CUIRASS,
                        com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_GREAVES, com.jayptucker.heroesevolved.helix.HelixItems.ECLIPSE_SABATONS);
                for (int i = 0; i < 4; i++) p.setItemSlot(SLOTS[i], com.jayptucker.heroesevolved.helix.EclipseArmour.charged(set.get(i).get()));
            });
            look(9, 13, -24, 0, 0, 1);
            act(20, com.jayptucker.heroesevolved.helix.Totality::toggle);
            shoot(2, name + "1-runs-out");
            shoot(34, name + "2-whole");
            step(1, () -> { var me = Minecraft.getInstance().player; me.yBodyRot = me.yBodyRotO = me.yHeadRot = me.yHeadRotO = 0; });
            look(1.2, 1.9, -4.2, 0, 1.2, 2);
            shoot(4, name + "3-behind");
            look(1.6, 1.7, -2.2, 0, 1.3, 0);
            shoot(4, name + "4-ring");
            look(-2, 1.6, 4.4, 0, 1.1, 0);
            shoot(4, name + "5-front");
            look(3, 1.9, 19.5, 0, .8, 10);
            shoot(4, name + "6-rim");
            step(1, () -> { TempestCamera.fix(null, null); Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON); });
            shoot(6, name + "7-own-eyes");
            // The ring at the top left, and the note that says which key it is.
            step(1, () -> Minecraft.getInstance().options.hideGui = false);
            shoot(40, name + "7-screen");
            step(1, () -> Minecraft.getInstance().options.hideGui = true);
            act(1, p -> {
                int held = com.jayptucker.heroesevolved.helix.Totality.holding(p);
                log("holds " + held + " " + (held == 2 ? "PASS" : "FAIL"));
                if (held != 2) PreviewQuiet.report("NEW_ORES FAIL: Totality holds " + held + " of the two in it");
            });
            look(3.2, 2.1, -4.6, 0, 1.2, 2);
            act(1, com.jayptucker.heroesevolved.helix.Totality::toggle);
            shoot(4, name + "8-ends");
            step(30, () -> { });
        }
    }

    /** Each ore in the rock it is found in, nine wide, and the blocks made of them along the foot. */
    private static void wall() {
        stage(0);
        hour(6000);
        act(1, p -> {
            Block[] rock = {Blocks.STONE, Blocks.SAND, Blocks.DEEPSLATE, Blocks.NETHERRACK}, ore = {OreItems.POLARITE_ORE.get(), OreItems.DAYGLASS_ORE.get(), OreItems.NIGHTGLASS_ORE.get(), OreItems.BALLAST_ORE.get()},
                    made = {OreItems.POLARITE_BLOCK.get(), OreItems.DAYGLASS_BLOCK.get(), OreItems.NIGHTGLASS_BLOCK.get(), OreItems.BALLAST_BLOCK.get()};
            for (int i = 0; i < 4; i++) for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++)
                put(p, 6 - i * 3 - x, y, 5, (x + y * 2 + i) % 3 == 0 || x == 1 && y == 1 ? ore[i] : rock[i]);
            for (int i = 0; i < 4; i++) put(p, 5 - i * 3, 0, 3, made[i]);
            put(p, -7, 0, 3, OreItems.LEAD_BLOCK.get());
        });
        look(.5, 2.4, -4, .5, 1.2, 5);
        shoot(20, "a1-ores-noon");
        look(5, 1.8, 1, 3.4, 1.3, 5);
        shoot(8, "a2-ores-near");
        look(-5, 1.8, 1, -3, 1.3, 5);
        shoot(8, "a3-ores-near");
        hour(18000);
        look(.5, 2.4, -4, .5, 1.2, 5);
        shoot(40, "a4-ores-midnight");
        // Where no light falls at all: only the Nightglass shows, until there is a torch.
        act(1, p -> {
            for (int x = -4; x <= 4; x++) for (int y = -1; y <= 4; y++) for (int z = -16; z <= -8; z++)
                put(p, x, y, z, Math.abs(x) < 4 && y >= 0 && y < 4 && z > -16 && z < -8 ? Blocks.AIR : (x * 5 + y * 3 + z) % 7 == 0 ? OreItems.NIGHTGLASS_ORE.get() : Blocks.DEEPSLATE);
            p.teleportTo(world(p), stage.x + 2, Y, stage.z - 10, 180, 0);
        });
        look(-1.5, 2.2, -8.6, .5, 1.4, -16);
        shoot(60, "a5-nightglass-in-the-dark");
        act(1, p -> put(p, -2, 0, -14, Blocks.TORCH));
        shoot(40, "a6-nightglass-by-a-torch");
    }

    private static void sets() {
        stage(1);
        hour(6000);
        String[] names = {"polarite", "dayglass", "nightglass", "ballast"};
        List<List<DeferredItem<OreArmorItem>>> sets = List.of(OreItems.POLARITE_ARMOR, OreItems.DAYGLASS_ARMOR, OreItems.NIGHTGLASS_ARMOR, OreItems.BALLAST_ARMOR);
        for (int i = 0; i < 4; i++) {
            var set = sets.get(i);
            act(1, p -> { p.teleportTo(world(p), stage.x, Y, stage.z, 0, 0); wear(p, set); });
            look(1, 1.55, 2, 0, 1.15, 0);
            shoot(12, "b" + (i + 1) + "a-" + names[i] + "-front");
            look(-.9, 1.75, -2.3, 0, 1.15, 0);
            shoot(4, "b" + (i + 1) + "b-" + names[i] + "-back");
        }
        act(1, p -> {
            bare(p);
            p.teleportTo(world(p), stage.x, Y, stage.z - 12, 0, 0);
            for (int i = 0; i < 4; i++) stand(p, 2.4 - i * 1.6, 0, 0, sets.get(i));
        });
        look(0, 1.6, 4.6, 0, 1, 0);
        shoot(14, "b5-stands");
        hour(18000);
        shoot(30, "b6-stands-midnight");
    }

    private static void lamp() {
        stage(2);
        hour(18000);
        act(1, p -> {
            p.teleportTo(world(p), stage.x, Y, stage.z - 14, 0, 0);
            for (int x = -4; x <= 4; x++) for (int z = -2; z <= 4; z++) {
                put(p, x, -1, z, x == 0 ? Blocks.WATER : Blocks.FARMLAND);
                if (x != 0) put(p, x, 0, z, Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 3 + Math.floorMod(x + z, 5)));
            }
            put(p, 0, 0, 1, Blocks.OAK_FENCE);
            put(p, 0, 1, 1, Blocks.OAK_FENCE);
            put(p, 0, 2, 1, OreItems.DAYLIGHT_LAMP.get());
            foe(p, EntityType.ZOMBIE, 6, 0, 1); foe(p, EntityType.ZOMBIE, -6, 0, 2);
            // One-Way Glass, dark side to the lamp and clear side to it, before a gold block each.
            for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) {
                put(p, 7 + x, y, -5, OreItems.ONE_WAY_GLASS.get().defaultBlockState().setValue(DirectionalBlock.FACING, Direction.NORTH));
                put(p, -9 + x, y, -5, OreItems.ONE_WAY_GLASS.get().defaultBlockState().setValue(DirectionalBlock.FACING, Direction.SOUTH));
                put(p, 7 + x, y, -2, Blocks.GOLD_BLOCK); put(p, -9 + x, y, -2, Blocks.GOLD_BLOCK);
            }
        });
        look(5, 3.5, -7, 0, 1, 1);
        shoot(50, "c1-lamp-midnight");
        hour(6000);
        look(0, 2, -14, 0, 1.4, -5);
        shoot(20, "c2-one-way-glass");
    }

    private static void shield() {
        stage(3);
        hour(6000);
        act(1, p -> {
            p.teleportTo(world(p), stage.x, Y, stage.z - 6, 0, 0);
            put(p, 0, 0, 0, HelixMachines.METEOR_DEFLECTOR.get());
            put(p, 6, 0, 0, HelixMachines.METEOR_RADAR.get());
            for (int x = -30; x <= 30; x += 12) for (int y = 0; y < 5; y++) put(p, x, y, 24, Blocks.STONE_BRICKS);
        });
        Consumer<ServerPlayer> show = p -> ((MeteorDeflector.Entity) world(p).getBlockEntity(block(0, 0, 0))).setPreviewing(true);
        act(2, show);
        look(0, 26, -88, 0, 14, 0);
        shoot(60, "d1-bubble-noon");
        look(4, 3, -14, 0, 9, 14);
        shoot(4, "d2-bubble-inside");
        hour(18000);
        act(2, p -> { var s = (MeteorDeflector.Entity) world(p).getBlockEntity(block(0, 0, 0)); s.setPreviewing(false); s.setUpgrades(3); s.setPreviewing(true); });
        look(0, 34, -118, 0, 18, 0);
        shoot(60, "d3-bubble-midnight-three-upgrades");
        look(2.4, 1.8, -3.4, 2.4, .6, 0);
        shoot(4, "d4-machines");
        act(1, p -> ((MeteorDeflector.Entity) world(p).getBlockEntity(block(0, 0, 0))).setPreviewing(false));
    }

    private static double from;
    private static int flewAt;
    private static void pads() {
        for (int row : new int[] {1, 4}) {
            stage(4 + row / 4);
            hour(row == 1 ? 6000 : 18000);
            act(1, p -> {
                for (int i = 0; i < row; i++) put(p, 0, 0, -i, OreGear.LAUNCH_PAD.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
                put(p, 2, 0, 0, Blocks.TORCH); put(p, -2, 0, 0, Blocks.TORCH);
                p.teleportTo(world(p), stage.x, Y, stage.z - 8, 0, 0);
            });
            look(3.4, 2, -4.5, 0, .3, -1);
            shoot(14, "e" + row + "a-pads");
            look(8, 2.4, 1, 0, 1.8, 3);
            step(4, () -> { });
            act(1, p -> p.teleportTo(world(p), stage.x, Y + .2, stage.z, 0, 0));
            step(1, () -> { from = Minecraft.getInstance().player.getZ(); flewAt = 0; });
            for (int i = 0; i < 6; i++) { int n = i; step(2, () -> { if (Minecraft.getInstance().player.getY() > Y + .5 && flewAt == 0) { flewAt = 1; capture = "e" + row + "b-thrown.png"; log("flying at step " + n); } }); }
            step(45, () -> {
                var me = Minecraft.getInstance().player;
                double far = me.getZ() - stage.z, least = row == 1 ? 14 : 48, most = row == 1 ? 22 : 72;
                boolean ok = far > least && far < most && me.onGround();
                log(row + " pads threw " + far + " blocks " + (ok ? "PASS" : "FAIL"));
                if (!ok) PreviewQuiet.report("NEW_ORES FAIL: " + row + " pads threw " + far + " blocks, on the ground " + me.onGround());
            });
        }
    }

    private static void flasks() {
        for (boolean night : new boolean[] {false, true}) for (Flasks.Kind kind : Flasks.Kind.values()) {
            stage(6 + kind.ordinal() + (night ? 4 : 0));
            hour(night ? 18000 : 6000);
            String name = "f" + (kind.ordinal() + 1) + (night ? "n-" : "d-") + kind.name().toLowerCase(java.util.Locale.ROOT);
            act(1, p -> {
                p.teleportTo(world(p), stage.x + 1, Y, stage.z - 9, 0, 0);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(kind.item()));
                boolean dead = kind == Flasks.Kind.DAYGLASS;
                foe(p, dead ? EntityType.HUSK : EntityType.PILLAGER, -2.5, 0, 1); foe(p, dead ? EntityType.SKELETON : EntityType.PILLAGER, 2, 0, 2.5);
                if (kind == Flasks.Kind.BALLAST) foe(p, EntityType.PHANTOM, 1, 8, 1);
                PROPS.forEach(e -> { if (e instanceof Mob m) m.setTarget(null); });
            });
            look(3.5, 4.2, -11, 0, 1.4, 0);
            act(12, p -> Flasks.breaks(world(p), stage, kind, p, null));
            shoot(3, name + "-1");
            shoot(kind == Flasks.Kind.DAYGLASS ? 4 : 26, name + "-2");
            if (kind == Flasks.Kind.NIGHTGLASS || kind == Flasks.Kind.BALLAST) shoot(60, name + "-3");
        }
    }

    private static void cache() {
        stage(15);
        hour(6000);
        act(1, p -> {
            for (int x = -3; x <= 3; x++) for (int y = 0; y < 3; y++) put(p, x, y, 2, (x * 3 + y) % 5 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS);
            put(p, 0, 1, 2, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
            p.teleportTo(world(p), stage.x - 1.5, Y, stage.z - .6, -30, 0);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(OreGear.NIGHTGLASS_PANEL.get()));
        });
        look(1.4, 1.9, -2.6, 0, 1.3, 2);
        shoot(14, "g1-chest");
        act(1, p -> {
            BlockPos at = block(0, 1, 2);
            p.getMainHandItem().onItemUseFirst(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));
            if (!(world(p).getBlockEntity(at) instanceof HiddenCacheBlock.Entity)) PreviewQuiet.report("NEW_ORES FAIL: the panel hid nothing");
        });
        shoot(14, "g2-hidden");
    }

    private static void icons() {
        stage(16);
        hour(6000);
        List<ItemLike> all = new ArrayList<>(OreGear.all());
        all.addAll(OreItems.all());
        for (int page = 0; page * 36 < all.size(); page++) {
            int first = page * 36;
            act(1, p -> {
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                for (int i = 0; i < 36 && first + i < all.size(); i++) p.getInventory().setItem(i, new ItemStack(all.get(first + i)));
                p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(OreGear.BALLAST_HAMMER.get()));
            });
            step(6, () -> { var mc = Minecraft.getInstance(); mc.setScreen(new InventoryScreen(mc.player)); });
            shoot(8, "h" + (page + 1) + "-icons");
            step(1, () -> Minecraft.getInstance().setScreen(null));
        }
        // What is held.
        for (var held : List.of(OreGear.BALLAST_HAMMER.get(), OreItems.POLARITE_MAGNET.get(), Flasks.Kind.DAYGLASS.item(), OreGear.OVERCHARGE_SYRINGE.get())) {
            act(1, p -> { p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(held)); p.teleportTo(world(p), stage.x, Y, stage.z, 0, 0); });
            look(1.2, 1.5, 2, 0, 1, .2);
            shoot(8, "i-" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held).getPath());
        }
    }

    // ------------------------------------------------------------------ running it

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(70);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.options.renderDistance().set(9);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("NewOres-" + System.currentTimeMillis(),
                    new LevelSettings("New ores", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(37L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (++age >= 100) mc.getToasts().clear();
        if (age == 104) server(com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        if (age == 110) server(p -> {
            CryoChamberService.release(p);
            p.setGameMode(GameType.SURVIVAL);
            p.getAbilities().invulnerable = true;
            p.onUpdateAbilities();
            p.teleportTo(world(p), stage.x, stage.y, stage.z, 0, 0);
        });
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 170) { script(); due = age + 1; log(STEPS.size() + " steps"); }
        while (!STEPS.isEmpty() && age >= due + WAITS.getFirst()) {
            due += WAITS.removeFirst();
            STEPS.removeFirst().run();
            if (capture != null) return;
        }
        if (STEPS.isEmpty() && age > due + 5) {
            PreviewQuiet.report("NEW_ORES_RESULT " + (photos > 0 ? "PASS" : "FAIL") + ": " + photos + " photos");
            PreviewQuiet.quit();
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            photos++;
            log("CAPTURE " + capture);
        } catch (Exception e) {
            PreviewQuiet.report("NEW_ORES FAIL: " + capture + " " + e);
        }
        capture = null;
    }
}
