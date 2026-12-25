package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.screen.GuardScreens;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.formula.MachineMenu;
import com.jayptucker.heroesevolved.formula.SynthesisStationBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.helix.CellMachine;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.GuardMenu;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.helix.HelixMachines;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.ore.OreGear;
import com.jayptucker.heroesevolved.ore.OreItems;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlockEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.trailer.FilmCamera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Every machine's screen at work and waiting, JEI's pages for them (and that its + button really picks a piece and sets it out), the
 * healing pod with somebody in it, and what Jade says of each. One scene after another, each given time to reach the client.
 *
 * <pre>./gradlew runClient --init-script tools/machines-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MachinesPreview {
    private static final int X = 1200, Y = -60, Z = 0;
    private static boolean started;
    private static int ticks, worldTicks, passed, failed, at = -1, wait = 170;
    private static String pending;
    private static final List<Runnable> SCENES = new ArrayList<>();
    /** Where the mouse rests, in the open screen's own places; off it when null. */
    private static int[] mouse;

    private static void check(String what, boolean ok) {
        if (ok) passed++; else failed++;
        PreviewQuiet.report("MACHINES " + (ok ? "PASS" : "FAIL") + ": " + what);
    }

    private static Minecraft mc() { return Minecraft.getInstance(); }

    private static void server(Consumer<ServerPlayer> action) {
        var server = mc().getSingleplayerServer();
        var id = mc().player.getUUID();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); } catch (Throwable t) { check("a server step threw " + t, false); t.printStackTrace(); }
        });
    }

    private static BlockPos spot(int i) { return new BlockPos(X + i * 3, Y, Z + 4); }

    /** What to do, then {@code after} ticks before the next. */
    private static void then(int after, Runnable run) { SCENES.add(() -> { wait = after; run.run(); }); }
    private static void shot(String name) { SCENES.add(() -> { wait = 3; pending = name + ".png"; }); }

    /** Opens the machine at {@code spot} once {@code set} has seen to what is in it. */
    private static <T extends BlockEntity> void open(int spot, Class<T> type, Consumer<T> set) {
        then(26, () -> {
            mouse = null;
            mc().setScreen(null);
            server(p -> {
                p.teleportTo(p.serverLevel(), spot(spot).getX() + 0.5, Y, spot(spot).getZ() - 1.5, 0, 25);
                p.closeContainer();
                T machine = type.cast(p.level().getBlockEntity(spot(spot)));
                set.accept(machine);
                p.openMenu((MenuProvider) machine);
            });
        });
    }

    private static void hover(int x, int y) { then(8, () -> mouse = new int[] {x, y}); }

    private static void poke(Object machine, String field, int value) {
        try {
            var f = machine.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.setInt(machine, value);
        } catch (ReflectiveOperationException e) { check("the preview can set " + field, false); }
    }

    private static void poke(Object machine, String field, double value) {
        try {
            var f = machine.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.setDouble(machine, value);
        } catch (ReflectiveOperationException e) { check("the preview can set " + field, false); }
    }

    private static ItemStack of(net.minecraft.world.level.ItemLike item, int n) { return new ItemStack(item, n); }

    private static ItemStack enchanted(ServerLevel level, net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        var all = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        stack.enchant(all.getOrThrow(Enchantments.UNBREAKING), 3);
        stack.enchant(all.getOrThrow(Enchantments.MENDING), 1);
        return stack;
    }

    private static void bench(SuitFabricatorBlockEntity bench, String pattern, ItemStack... in) {
        poke(bench, "progress", 0);
        bench.clearContent();
        bench.charge();
        bench.choose(pattern == null ? null : SuitPatterns.byId(pattern));
        for (int i = 0; i < in.length; i++) bench.setItem(i, in[i]);
    }

    private static void stage(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int dx = -8; dx <= 32; dx++) for (int dz = -8; dz <= 12; dz++) {
            level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            if (dz == 7) for (int dy = 0; dy < 5; dy++) level.setBlockAndUpdate(new BlockPos(X + dx, Y + dy, Z + dz), Blocks.DEEPSLATE_TILES.defaultBlockState());
        }
        Block[] row = {SuitItems.SUIT_FABRICATOR.get(), ModBlocks.CENTRIFUGE.get(), ModBlocks.SYNTHESIS_STATION.get(), ModBlocks.ABILITY_DAMPENER.get(),
                HelixMachines.METEOR_RADAR.get(), HelixMachines.METEOR_DEFLECTOR.get()};
        for (int i = 0; i < row.length; i++) level.setBlockAndUpdate(spot(i), row[i].defaultBlockState());
        BlockState pod = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.FACING, Direction.NORTH);
        level.setBlock(spot(6), pod, Block.UPDATE_ALL);
        level.setBlock(spot(6).above(), pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        p.setGameMode(GameType.SURVIVAL);
        // Things to work with.
        var inventory = p.getInventory();
        inventory.clearContent();
        ItemStack[] carried = {of(OreItems.POLARITE_INGOT.get(), 31), of(OreItems.DAYGLASS_BLOCK_ITEM.get(), 6), of(Items.DIAMOND_HELMET, 1), of(Items.NETHERITE_CHESTPLATE, 1),
                of(HelixItems.HELIX_PLATE.get(), 12), of(SuitItems.LEAD_INGOT.get(), 40), of(Items.STRING, 12), of(Items.NETHER_STAR, 1), of(ModItems.AEROLITE_INGOT.get(), 5),
                of(OreItems.BALLAST_INGOT.get(), 9), of(Items.SAND, 64), of(Items.BOOK, 5), of(ModItems.DAMPENER_RANGE_UPGRADE.get(), 2), CoronaCellItem.full(),
                of(SuitItems.ARAMID_FIBER.get(), 16), of(SuitItems.CERAMIC_PLATE.get(), 8), of(ModItems.BUFFERED_SALINE.get(), 3), of(Items.DIAMOND, 7)};
        for (int i = 0; i < carried.length; i++) inventory.setItem(i < 9 ? i : i + 2, carried[i]);
    }

    private static void script() {
        boolean onlyPod = "pod".equals(System.getProperty("heroes.preview.only"));
        boolean jei = ModList.get().isLoaded("jei"), jade = ModList.get().isLoaded("jade");
        // ---- the Suit Fabricator
        open(0, SuitFabricatorBlockEntity.class, b -> bench(b, null));
        shot("01-fabricator-empty");
        open(0, SuitFabricatorBlockEntity.class, b -> bench(b, "dayglass_chestplate", of(Items.DIAMOND_CHESTPLATE, 1), of(OreItems.DAYGLASS_BLOCK_ITEM.get(), 2)));
        shot("02-fabricator-dayglass");
        open(0, SuitFabricatorBlockEntity.class, b -> { bench(b, "eclipse_cuirass", of(Items.NETHERITE_CHESTPLATE, 1), of(HelixItems.HELIX_PLATE.get(), 4), of(Items.NETHER_STAR, 1)); });
        then(26, () -> server(p -> { if (!p.containerMenu.clickMenuButton(p, SuitFabricatorMenu.PRESS)) check("the press came down", false); }));
        shot("03-fabricator-pressing");
        then(80, () -> {});
        shot("04-fabricator-done");
        SCENES.add(() -> { wait = 1; check("the press leaves an Eclipse Chestplate in the tray", mc().player.containerMenu.getSlot(SuitFabricatorMenu.RESULT).getItem().is(HelixItems.ECLIPSE_CUIRASS.get())); });
        then(8, () -> server(p -> {
            p.closeContainer();
            p.setItemSlot(EquipmentSlot.HEAD, enchanted(p.serverLevel(), Items.NETHERITE_HELMET));
            p.setItemSlot(EquipmentSlot.LEGS, enchanted(p.serverLevel(), Items.NETHERITE_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET, enchanted(p.serverLevel(), Items.NETHERITE_BOOTS));
        }));
        open(0, SuitFabricatorBlockEntity.class, b -> bench(b, "lining_chestplate", enchanted((ServerLevel) b.getLevel(), Items.NETHERITE_CHESTPLATE), of(SuitItems.LEAD_INGOT.get(), 1)));
        shot("05-fabricator-lining");
        open(0, SuitFabricatorBlockEntity.class, b -> {
            ItemStack sword = enchanted((ServerLevel) b.getLevel(), Items.DIAMOND_SWORD);
            sword.setDamageValue(1300);
            bench(b, "repair", sword, of(Items.DIAMOND, 1));
        });
        shot("06-fabricator-repair");
        open(0, SuitFabricatorBlockEntity.class, b -> bench(b, "velocity_suit", of(SuitItems.ARAMID_FIBER.get(), 4)));
        hover(83 + 21, 88);
        shot("07-fabricator-tooltip");
        int tab = 0;
        for (String id : List.of("polarite_chestplate", "nightglass_chestplate", "ballast_chestplate", "aerolite_chestplate", "radiation_coat")) {
            open(0, SuitFabricatorBlockEntity.class, b -> bench(b, id));
            shot("08-tab-" + ++tab + "-" + id);
        }
        // ---- the Centrifuge and the Synthesis Station
        open(1, CentrifugeBlockEntity.class, c -> {
            c.clearContent();
            c.stock();
            c.setItem(CentrifugeBlockEntity.INPUT, of(Items.SAND, 48));
            c.setItem(CentrifugeBlockEntity.OUTPUT, of(Items.GOLD_NUGGET, 18));
            c.setItem(4, of(Items.IRON_NUGGET, 9));
            c.setItem(5, of(OreItems.DAYGLASS_SHARD.get(), 1));
            poke(c, "charge", 1);
            poke(c, "total", CentrifugeBlockEntity.METAL_TICKS);
            poke(c, "progress", 40);
        });
        shot("10-centrifuge-sand");
        open(1, CentrifugeBlockEntity.class, c -> {
            c.clearContent();
            c.stock();
            c.setItem(CentrifugeBlockEntity.INPUT, enchanted((ServerLevel) c.getLevel(), Items.NETHERITE_PICKAXE));
            poke(c, "charge", 0);
            poke(c, "progress", 0);
        });
        shot("11-centrifuge-wants-a-book");
        open(2, SynthesisStationBlockEntity.class, s -> {
            s.stock();
            for (int i = 0; i < 3; i++) s.setItem(i, of(OreGear.SALINE_SYRINGE.get(), 1));
            s.setItem(SynthesisStationBlockEntity.INGREDIENT, of(Items.GLOW_BERRIES, 5));
        });
        then(190, () -> {});
        shot("12-synthesis-brewing");
        // ---- the guards
        open(3, AbilityDampenerBlockEntity.class, d -> { d.swapCell(ItemStack.EMPTY); });
        shot("13-dampener-no-cell");
        open(3, AbilityDampenerBlockEntity.class, d -> { d.setUpgrades(2); d.stock(); d.fill(DampenerGeometry.capacity(2)); });
        then(20, () -> server(p -> { for (int i = 0; i < 6; i++) p.containerMenu.clickMenuButton(p, GuardMenu.MORE); }));
        shot("14-dampener-32");
        hover(119 + 28, 70);
        shot("15-dampener-tooltip");
        then(4, () -> server(p -> { if (p.level().getBlockEntity(spot(3)) instanceof AbilityDampenerBlockEntity d && d.enabled()) d.pressed(p, GuardMenu.TOGGLE); }));
        open(4, CellMachine.Entity.class, CellMachine.Entity::stock);
        shot("16-fallfinder-old-world");
        // In the new world, with something to hear: the same screen, told what one there would tell it.
        then(12, () -> {
            mouse = null;
            var menu = new GuardMenu(ModMenus.FALLFINDER, 0, mc().player.getInventory());
            menu.getSlot(0).set(CoronaCellItem.full());
            menu.getSlot(1).set(new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get()));
            int[] says = {870, 0, 1, 320, 0, 4, 0, 62, 48, 0, 1, 205, 130, 0, 2, 310, 210, 14, 3, 118, 285, 0};
            for (int i = 0; i < says.length; i++) menu.setData(i, says[i]);
            mc().setScreen(new GuardScreens.Fallfinder(menu, mc().player.getInventory(), HelixMachines.METEOR_RADAR.get().getName()));
        });
        shot("17-fallfinder-new-world");
        open(5, CellMachine.Entity.class, m -> { m.setUpgrades(1); m.stock(); });
        shot("18-sky-shield");
        hover(182 + 20, 68);
        shot("19-sky-shield-tooltip");
        // ---- what the lining says on a piece
        then(20, () -> {
            mouse = null;
            mc().setScreen(null);
            server(p -> {
                p.closeContainer();
                ItemStack lined = enchanted(p.serverLevel(), Items.NETHERITE_CHESTPLATE);
                lined.set(ModItems.LEAD_LINED.get(), net.minecraft.util.Unit.INSTANCE);
                p.setItemSlot(EquipmentSlot.CHEST, lined);
            });
        });
        then(10, () -> mc().setScreen(new InventoryScreen(mc().player)));
        hover(16, 34);
        shot("20-lined-tooltip");
        // ---- JEI
        if (jei) {
            then(4, () -> { mouse = null; check("JEI's runtime is up", CompatPreviewJei.ready()); });
            String[][] pages = {{"suit_fabricator", "polarite_chestplate"}, {"suit_fabricator", "eclipse_cuirass"}, {"suit_fabricator", "lining_chestplate"}, {"suit_fabricator", "repair"},
                    {"centrifuge", "minecraft_sand"}, {"centrifuge", "enchantments"}, {"centrifuge", "heroesevolved_regenerative_blood_sample"}, {"synthesis", ""}};
            for (String[] page : pages) {
                then(14, () -> CompatPreviewJei.showRecipe(page[0], page[1]));
                shot("30-jei-" + page[0] + "-" + page[1]);
            }
            // From the machine's own screen, where JEI has its + to press.
            open(0, SuitFabricatorBlockEntity.class, b -> bench(b, null));
            then(14, () -> CompatPreviewJei.showRecipe("suit_fabricator", ""));
            shot("31-jei-from-the-fabricator");
            then(14, () -> CompatPreviewJei.showUsesOf(Items.IRON_BOOTS));
            shot("31-jei-uses-of-iron-boots");
            then(14, () -> CompatPreviewJei.showUsesOf(ModItems.CRYOCHAMBER.get()));
            shot("32-jei-cryochamber");
            open(0, SuitFabricatorBlockEntity.class, b -> bench(b, null));
            then(14, () -> check("JEI's + on the Suit Fabricator answers", CompatPreviewJei.transfer("suit_fabricator", "polarite_helmet")));
            shot("33-jei-plus-polarite");
            SCENES.add(() -> { wait = 1; check("it picked the helmet and set out its ingots", mc().player.containerMenu instanceof SuitFabricatorMenu m
                    && m.pattern() == SuitPatterns.byId("polarite_helmet") && m.wants() == null); });
            open(1, CentrifugeBlockEntity.class, c -> { c.clearContent(); poke(c, "progress", 0); poke(c, "charge", 0); });
            then(14, () -> check("JEI's + on the Centrifuge answers", CompatPreviewJei.transfer("centrifuge", "minecraft_sand")));
            SCENES.add(() -> { wait = 1; check("sand goes in: " + mc().player.containerMenu.getSlot(0).getItem(), mc().player.containerMenu.getSlot(0).getItem().is(Items.SAND)); });
        }
        if (onlyPod) SCENES.clear();
        // ---- the pod
        then(30, () -> {
            mc().setScreen(null);
            server(p -> {
                for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) p.setItemSlot(slot, ItemStack.EMPTY);
                p.getInventory().clearContent();
                p.setGameMode(GameType.SURVIVAL);
                p.teleportTo(p.serverLevel(), spot(6).getX() + 0.5, Y, spot(6).getZ() - 1.2, 0, 12);
                if (p.level().getBlockEntity(spot(6)) instanceof CryoChamberBlockEntity pod) {
                    pod.energy().set(MachinePower.CRYOCHAMBER.capacity());
                    pod.swapCell(CoronaCellItem.full());
                }
            });
        });
        shot("40-pod-jade");
        if (jade) SCENES.add(() -> { wait = 1; check("Jade on the pod: " + CompatPreviewJade.target(), CompatPreviewJade.target().contains("corona")); });
        then(45, () -> {
            mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Vec3 pod = Vec3.atBottomCenterOf(spot(6)).add(0, 1.05, 0);
            FilmCamera.play(FilmCamera.Move.of(1, FilmCamera.Ease.NONE, new FilmCamera.Key(0, pod.add(-1.5, 0.35, -3), pod, 55, 0)));
            server(p -> {
                p.setHealth(3);
                p.addEffect(new MobEffectInstance(MobEffects.POISON, 6000));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6000));
                CryoChamberService.enter(p, spot(6), 0);
            });
        });
        shot("41-pod-healing");
        then(90, () -> {});
        shot("42-pod-healed");
        SCENES.add(() -> { wait = 1; check("whole again: " + mc().player.getHealth() + ", " + mc().player.getActiveEffects(), mc().player.getHealth() >= mc().player.getMaxHealth() && mc().player.getActiveEffects().isEmpty()); });
        // ---- what Jade says of the others
        if (jade) for (int i = 0; i < 6; i++) {
            int spot = i;
            then(24, () -> {
                mc().options.setCameraType(CameraType.FIRST_PERSON);
                FilmCamera.stop();
                server(p -> {
                    CryoChamberService.release(p);
                    if (spot == 0 && p.level().getBlockEntity(spot(0)) instanceof SuitFabricatorBlockEntity b) { bench(b, "eclipse_helm"); b.setItem(SuitFabricatorBlockEntity.CELL, ItemStack.EMPTY); }
                    p.teleportTo(p.serverLevel(), spot(spot).getX() + 0.5, Y, spot(spot).getZ() - 1.6, 0, 28);
                });
            });
            shot("50-jade-" + i);
        }
        SCENES.add(() -> {
            PreviewQuiet.report("MACHINES_RESULT " + (failed == 0 ? "PASS" : "FAIL") + ": " + passed + " passed, " + failed + " failed");
            PreviewQuiet.quit();
        });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.machines")) return;
        var mc = mc();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Machines-" + System.currentTimeMillis(),
                    new LevelSettings("Machines preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        int t = ++worldTicks;
        if (t == 104) server(com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        if (t == 110) {
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            server(CryoChamberService::release);
        }
        if (t == 150) server(p -> {
            ServerLevel world = p.getServer().overworld();
            for (int cx = (X - 16) >> 4; cx <= (X + 40) >> 4; cx++) for (int cz = (Z - 16) >> 4; cz <= (Z + 16) >> 4; cz++) world.setChunkForced(cx, cz, true);
            world.setDayTime(6000);
            p.teleportTo(world, X + 0.5, Y, Z + 0.5, 0, 20);
            p.removeAllEffects();
            stage(p);
        });
        if (t == 151) script();
        double scale = mc.getWindow().getGuiScale();
        if (t > 150) {
            double x = 2, y = 2;
            if (mouse != null && mc.screen instanceof AbstractContainerScreen<?> screen) {
                x = (screen.getGuiLeft() + mouse[0]) * scale;
                y = (screen.getGuiTop() + mouse[1]) * scale;
            }
            // (The window's own cursor tells nobody when it is moved for them.)
            poke(mc.mouseHandler, "xpos", x);
            poke(mc.mouseHandler, "ypos", y);
        }
        if (t > 220 && pending == null && --wait <= 0 && at + 1 < SCENES.size()) SCENES.get(++at).run();
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null || !Boolean.getBoolean("heroes.preview.machines")) return;
        var mc = mc();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("MACHINES_CAPTURE " + pending + " hud=" + !mc.options.hideGui + " " + (mc.screen == null ? "" : mc.screen.getClass().getSimpleName()));
        } catch (Exception ex) { check("screenshot " + pending + " " + ex, false); }
        pending = null;
    }
}
