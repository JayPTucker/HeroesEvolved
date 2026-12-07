package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.company.Canvass;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.company.CompanyRecords;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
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
 * A Company door knock, photographed from the side: two agents walking up to a house, the knock, the conversation in the
 * dialogue box (greeting, calling card, the question with its answers, the names on offer with Claire and Sylar), the
 * threat with a Nullifier drawn, a second visit's search at the chest, the agents' drops when killed, and four pages of
 * the Canvass Log. Run with {@code ./gradlew runClient --init-script tools/canvass-preview.init.gradle}; shots land in
 * {@code build/canvass-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CanvassPreview {
    private static final int PHOTOS = 13;
    /** The bed's foot; the house is 7 by 7 round it, its door on the south wall at (x, z + 3). */
    private static final BlockPos HOME = new BlockPos(1300, -60, 0);
    private static final BlockPos BED = HOME.offset(-2, 0, -1), CHEST = HOME.offset(2, 0, -2), DOOR = HOME.offset(0, 0, 3);
    private static boolean started;
    private static int ticks, age, photos, step, stepAge;
    private static String pending;
    private static volatile Canvass visit;
    private static final List<Step> steps = new ArrayList<>();

    /** Runs {@code act} once at least {@code delay} ticks have passed in this step and {@code ready} holds. */
    private record Step(String what, int delay, int timeout, BooleanSupplier ready, Runnable act) {}

    private static boolean on() { return Boolean.getBoolean("heroes.preview.canvass"); }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("CANVASS_PREVIEW FAIL step " + step + ": " + error); error.printStackTrace(); }
        });
    }

    private static void then(String what, int wait, BooleanSupplier ready, Runnable act) { steps.add(new Step(what, wait, 400, ready, act)); }

    private static void then(String what, int wait, Runnable act) { then(what, wait, () -> true, act); }

    private static void shot(String name) { pending = "canvass-" + name + ".png"; }

    private static void camera(Vec3 at, Vec3 look) { TempestCamera.fix(at, look); }

    private static void move(ServerPlayer p, Vec3 at, float yaw, float pitch) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void set(ServerLevel level, BlockPos at, BlockState state) { level.setBlockAndUpdate(at, state); }

    /** Text typed out in the box, a few ticks after the line changed. */
    private static boolean typed() { return DialogueScreen.open() && DialogueScreen.typed(); }

    /** A plank house round the bed: log corners, glass, a slab roof flush with the walls, a door south, a bed and a chest. */
    private static void house(ServerLevel level) {
        for (int cx = (HOME.getX() - 48) >> 4; cx <= (HOME.getX() + 48) >> 4; cx++)
            for (int cz = (HOME.getZ() - 48) >> 4; cz <= (HOME.getZ() + 48) >> 4; cz++) level.setChunkForced(cx, cz, true);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int y = -60; y <= -58; y++) {
            boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3, corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
            BlockState s = !wall ? Blocks.AIR.defaultBlockState() : corner ? Blocks.SPRUCE_LOG.defaultBlockState()
                    : y == -59 && (Math.abs(dx) == 1 || Math.abs(dz) == 1) ? Blocks.GLASS_PANE.defaultBlockState()
                    : Blocks.OAK_PLANKS.defaultBlockState();
            set(level, HOME.offset(dx, y + 60, dz), s);
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            set(level, HOME.offset(dx, 3, dz), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            set(level, HOME.offset(dx, -1, dz), Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        set(level, DOOR, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(level, DOOR.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        set(level, BED, bed.setValue(BedBlock.PART, BedPart.FOOT));
        set(level, BED.north(), bed.setValue(BedBlock.PART, BedPart.HEAD));
        set(level, CHEST, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        if (level.getBlockEntity(CHEST) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(ModItems.HELIXITE_SHARD.get(), 5));
            chest.setItem(1, new ItemStack(Items.BREAD, 6));
            chest.setItem(2, new ItemStack(Items.IRON_INGOT, 3));
        }
        set(level, HOME.offset(-2, 2, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(level, HOME.offset(2, 2, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        set(level, HOME.offset(2, 0, 2), Blocks.CRAFTING_TABLE.defaultBlockState());
        set(level, HOME.offset(-2, 0, 2), Blocks.BARREL.defaultBlockState());
        // A path to the door, grass and flowers round it.
        RandomSource r = RandomSource.create(7);
        for (int dz = 4; dz <= 20; dz++) set(level, HOME.offset(0, -1, dz), Blocks.DIRT_PATH.defaultBlockState());
        for (int i = 0; i < 140; i++) {
            int dx = r.nextInt(31) - 15, dz = r.nextInt(31) - 10;
            BlockPos at = HOME.offset(dx, 0, dz);
            if (Math.abs(dx) <= 4 && dz <= 4 || dx == 0 || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || !level.getBlockState(at).isAir()) continue;
            set(level, at, (r.nextInt(4) == 0 ? Blocks.DANDELION : Blocks.SHORT_GRASS).defaultBlockState());
        }
    }

    private static void script() {
        // ---- The house; the Company's own operations held off ----
        then("house", 0, () -> server(p -> {
            ServerLevel level = p.serverLevel();
            house(level);
            p.setRespawnPosition(Level.OVERWORLD, BED, 0, true, false);
            CompanyAttention.set(p, 0);
            try {
                var f = CompanyAttention.File.class.getDeclaredField("nextOp");
                f.setAccessible(true);
                f.setLong(CompanyAttention.file(p), Long.MAX_VALUE / 4);
            } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
            move(p, Vec3.atBottomCenterOf(HOME.offset(-1, 0, 0)), 180, 0);
        }));
        // ---- They walk up the path ----
        then("visit", 40, () -> server(p -> {
            visit = Canvass.start(p.serverLevel(), p, BED, Vec3.atBottomCenterOf(HOME.offset(1, 0, 20)));
            System.out.println("CANVASS_PREVIEW visit " + (visit != null));
            if (visit == null) PreviewQuiet.report("CANVASS_PREVIEW FAIL the Company would not come to the door");
        }));
        then("coming", 70, () -> visit != null, () -> {
            Vec3 lead = visit.lead().position();
            camera(lead.add(9, 2.2, -3.5), lead.add(0, 1.2, -2.5));
        });
        then("shot coming", 3, () -> shot("01-coming"));
        // ---- At the door ----
        then("hurry", 2, () -> server(p -> System.out.println("CANVASS_PREVIEW at the door " + visit.hurry())));
        then("knocking", 30, () -> visit.stage() == Canvass.Stage.KNOCKING, () -> {
            Vec3 door = Vec3.atBottomCenterOf(DOOR);
            camera(door.add(5.2, 1.4, 3.8), door.add(0, 1.1, 1.2));
        });
        then("shot knocking", 3, () -> shot("02-knocking"));
        then("the partner's hand, as clients see it", 1, () -> {
            var seen = Minecraft.getInstance().level.getEntity(visit.partner().getId());
            if (!(seen instanceof CompanyAgentEntity a) || !a.getMainHandItem().isEmpty() || a.holstered().isEmpty())
                PreviewQuiet.report("CANVASS_PREVIEW FAIL the client sees the partner holding "
                        + (seen instanceof CompanyAgentEntity a ? a.getMainHandItem() + ", hip " + a.holstered() : seen));
        });
        then("who holds what", 1, () -> server(p -> {
            for (CompanyAgentEntity a : List.of(visit.lead(), visit.partner()))
                System.out.println("CANVASS_PREVIEW " + (a == visit.lead() ? "lead" : "partner") + " hand " + a.getMainHandItem()
                        + " hip " + a.holstered() + " aiming " + a.aiming() + " target " + a.getTarget());
        }));
        // ---- The door opens; the conversation ----
        then("answer", 2, () -> server(p -> {
            ServerLevel level = p.serverLevel();
            BlockState d = level.getBlockState(DOOR);
            if (d.getBlock() instanceof DoorBlock door) door.setOpen(p, level, d, DOOR, true);
            move(p, Vec3.atBottomCenterOf(DOOR).add(0, 0, -0.2), 0, 5);
            System.out.println("CANVASS_PREVIEW answered " + visit.answer(p));
        }));
        then("greeting framed", 8, () -> {
            // The box covers the lower half: the two of them framed in the upper half.
            Vec3 mid = Vec3.atBottomCenterOf(DOOR).add(0, 0, 1.0);
            camera(mid.add(4.4, 2.3, 3.6), mid.add(0, -0.2, 0));
        });
        then("shot greeting", 6, CanvassPreview::typed, () -> shot("03-greeting"));
        then("advance", 2, () -> server(Dialogue::advance));
        then("shot card", 8, CanvassPreview::typed, () -> shot("04-calling-card"));
        then("advance", 2, () -> server(Dialogue::advance));
        then("shot question", 8, CanvassPreview::typed, () -> shot("05-question"));
        then("a name", 2, () -> server(p -> Dialogue.choose(p, 0)));
        then("shot names", 8, CanvassPreview::typed, () -> shot("06-names"));
        // "...Forget it.": after Claire and Sylar (no other player is on to name in a preview).
        then("forget it", 2, () -> server(p -> Dialogue.choose(p, 2)));
        then("folks", 8, CanvassPreview::typed, () -> server(Dialogue::advance));
        then("the threat framed", 8, CanvassPreview::typed, () -> {
            Vec3 lead = visit.lead().position();
            // From the side: his arm and the Nullifier out toward the doorway, above the box.
            camera(lead.add(3.3, 1.9, 2.4), lead.add(0, -0.5, -0.5));
        });
        then("shot threat", 20, () -> shot("07-threat"));
        then("threat check", 2, () -> server(p -> {
            ItemStack held = visit.lead().getMainHandItem();
            System.out.println("CANVASS_PREVIEW threat holding " + held + " answer " + visit.answer());
            if (!com.jayptucker.heroesevolved.dampener.Nullifier.is(held))
                PreviewQuiet.report("CANVASS_PREVIEW FAIL the threat came without a Nullifier drawn: " + held);
            Dialogue.advance(p);
        }));
        // ---- Another day: someone on file says no, and they search ----
        then("second visit", 30, () -> server(p -> {
            CompanyOps.callOffAll();
            ServerLevel level = p.serverLevel();
            BlockState d = level.getBlockState(DOOR);
            if (d.getBlock() instanceof DoorBlock door) door.setOpen(p, level, d, DOOR, false);
            CompanyAttention.set(p, 34);
            move(p, Vec3.atBottomCenterOf(HOME.offset(5, 0, 6)), 150, 5);
            visit = Canvass.start(level, p, BED, Vec3.atBottomCenterOf(HOME.offset(1, 0, 12)));
            if (visit == null) { PreviewQuiet.report("CANVASS_PREVIEW FAIL no second visit"); return; }
            visit.hurry();
        }));
        then("they ask", 20, () -> visit != null && visit.stage() == Canvass.Stage.KNOCKING,
                () -> server(p -> visit.decide(Canvass.Answer.DENIED, null, null)));
        then("search framed", 2, () -> {
            Vec3 chest = Vec3.atBottomCenterOf(CHEST);
            // From near the ceiling, so the open chest shows past whoever is at it.
            camera(Vec3.atBottomCenterOf(HOME).add(-0.6, 2.5, 0.8), chest.add(0, 0.3, 0));
        });
        steps.add(new Step("chest open", 10, 900, () -> Minecraft.getInstance().level.getBlockEntity(CHEST) instanceof ChestBlockEntity c
                && c.getOpenNess(1) > 0.85F, () -> shot("08-search")));
        // ---- Killed: their Nullifiers, what they took, and the log ----
        then("killed", 4, () -> server(p -> {
            System.out.println("CANVASS_PREVIEW search stage " + visit.stage());
            ServerLevel level = p.serverLevel();
            CompanyRecords.detained(level, "Odile Marsh", "the village by the river");
            CompanyRecords.tip(level, "Rhea", "Tomas");
            for (CompanyAgentEntity a : List.of(visit.lead(), visit.partner()))
                a.hurt(p.damageSources().playerAttack(p), 1000);
        }));
        then("drops framed", 70, () -> {
            Vec3 c = Vec3.atBottomCenterOf(HOME.offset(1, 0, -1));
            camera(c.add(-2.6, 2.2, 2.9), c.add(0.2, 0.1, -0.2));
        });
        then("shot drops", 4, () -> shot("09-dropped"));
        then("the log", 2, () -> server(p -> {
            List<ItemEntity> drops = p.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(HOME).inflate(8));
            int nullifiers = 0;
            ItemStack log = ItemStack.EMPTY;
            for (ItemEntity e : drops) {
                if (com.jayptucker.heroesevolved.dampener.Nullifier.is(e.getItem())) nullifiers++;
                if (e.getItem().is(Items.WRITTEN_BOOK)) log = e.getItem().copy();
            }
            System.out.println("CANVASS_PREVIEW drops " + drops.size() + " nullifiers " + nullifiers + " log " + !log.isEmpty());
            if (nullifiers < 2 || log.isEmpty()) PreviewQuiet.report("CANVASS_PREVIEW FAIL drops: " + nullifiers + " Nullifiers, log " + !log.isEmpty());
            else p.getInventory().add(log);
        }));
        then("open the log", 6, () -> {
            var mc = Minecraft.getInstance();
            ItemStack log = ItemStack.EMPTY;
            for (ItemStack s : mc.player.getInventory().items) if (s.is(Items.WRITTEN_BOOK)) log = s;
            var access = BookViewScreen.BookAccess.fromItem(log);
            if (log.isEmpty() || access == null) PreviewQuiet.report("CANVASS_PREVIEW FAIL no log in hand");
            else mc.setScreen(new BookViewScreen(access));
        });
        then("shot log", 6, () -> shot("10-log"));
        int[] pages = {2, 3, 4};
        String[] names = {"11-log-at-large", "12-log-doors", "13-log-names"};
        for (int i = 0; i < pages.length; i++) {
            int page = pages[i];
            String name = names[i];
            then("page " + page, 2, () -> { if (Minecraft.getInstance().screen instanceof BookViewScreen b) b.setPage(page); });
            then("shot page " + page, 4, () -> shot(name));
        }
        then("done", 8, () -> {
            System.out.println("CANVASS_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
            if (photos < PHOTOS) PreviewQuiet.report("CANVASS_PREVIEW FAIL only " + photos + " photos");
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
            mc.createWorldOpenFlows().createFreshLevel("Canvass-" + System.currentTimeMillis(),
                    new LevelSettings("Canvass preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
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
            PreviewQuiet.report("CANVASS_PREVIEW FAIL timed out at '" + s.what() + "'");
            s.act().run();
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
            System.out.println("CANVASS_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("CANVASS_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
