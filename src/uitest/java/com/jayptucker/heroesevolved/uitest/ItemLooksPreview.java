package com.jayptucker.heroesevolved.uitest;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * How our items and machines look: every item we register in one grid, drawn as a slot draws it; the six machines at rest
 * and working, by day, from behind and by night, then each close to; a few things in the hand; both protective suits on
 * stands, to hold their icons against. Everything is looked up by id, so the same driver photographs an older build for
 * a before and after. Superflat, 2400 blocks from spawn; screenshots go to build/item-looks-preview/screenshots.
 *
 * <pre>./gradlew runClient --init-script tools/item-looks-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ItemLooksPreview {
    private static final int X = 2400, Y = -60, Z = 0;
    private static final String[] MACHINES = {"centrifuge", "synthesis_station", "suit_fabricator", "ability_dampener", "meteor_radar", "meteor_deflector"};
    private static final String[] HELD = {"cryochamber", "formula_syringe", "trace_scanner", "synthesis_station"};
    private static final int CLOSE = 420, HANDS = CLOSE + MACHINES.length * 30, SUITS = HANDS + HELD.length * 30, END = SUITS + 60;
    private static final int EXPECTED = 4 + MACHINES.length + HELD.length + 1;
    private static boolean started;
    private static int ticks, worldTicks, photos;
    private static String pending;

    private static ResourceLocation ours(String id) { return ResourceLocation.fromNamespaceAndPath("heroesevolved", id); }
    private static ItemStack item(String id) { return new ItemStack(BuiltInRegistries.ITEM.get(ours(id))); }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("server step", () -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID()))));
    }

    private static void stand(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        onServer(mc, p -> p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch));
    }

    /** A machine facing the camera (which stands to the north of it), at rest or working. */
    private static BlockState machine(String id, boolean on) {
        Block block = BuiltInRegistries.BLOCK.get(ours(id));
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(HorizontalDirectionalBlock.FACING)) state = state.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        for (var property : state.getProperties())
            if (property instanceof BooleanProperty flag && (flag.getName().equals("lit") || flag.getName().equals("active"))) state = state.setValue(flag, on);
        return state;
    }

    private static BlockPos at(int i, boolean on) { return new BlockPos(X + 5 - i * 2, on ? Y : Y + 1, on ? Z + 2 : Z + 5); }

    private static void stage(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int dx = -9; dx <= 9; dx++)
            for (int dz = -9; dz <= 9; dz++) level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
        for (int dx = -9; dx <= 9; dx++) level.setBlockAndUpdate(new BlockPos(X + dx, Y, Z + 5), Blocks.SMOOTH_QUARTZ.defaultBlockState());
        for (int i = 0; i < MACHINES.length; i++) {
            level.setBlockAndUpdate(at(i, false), machine(MACHINES[i], false));
            level.setBlockAndUpdate(at(i, true), machine(MACHINES[i], false));
        }
        String[][] suits = {{"radiation_hood", "radiation_coat", "radiation_trousers", "radiation_boots"}, {"velocity_cowl", "velocity_suit", "velocity_leggings", "velocity_boots"}};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int s = 0; s < suits.length; s++) {
            ArmorStand stand = new ArmorStand(level, X + 1.5 - s * 2, Y, Z - 6.5);
            stand.setYRot(0);
            for (int i = 0; i < 4; i++) stand.setItemSlot(slots[i], item(suits[s][i]));
            level.addFreshEntity(stand);
        }
    }

    /** Working is shown on the client only: the server's machines have no power, and would switch themselves off again. */
    private static void work(Minecraft mc) {
        for (int i = 0; i < MACHINES.length; i++) mc.level.setBlock(at(i, true), machine(MACHINES[i], true), Block.UPDATE_ALL);
    }

    /** Every item of ours, as an inventory slot shows it, twice the size. */
    private static final class Grid extends Screen {
        private final List<Item> items = BuiltInRegistries.ITEM.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("heroesevolved")).toList();

        Grid() { super(Component.literal("items")); }

        @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) { g.fill(0, 0, width, height, 0xFFC6C6C6); }

        @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            super.render(g, mouseX, mouseY, partial);
            int columns = 14, rows = -Math.floorDiv(-items.size(), columns);
            float scale = Math.min(width / (columns * 18F + 4), height / (rows * 18F + 4));
            g.pose().pushPose();
            g.pose().scale(scale, scale, 1);
            for (int i = 0; i < items.size(); i++) {
                int x = 2 + i % columns * 18, y = 2 + i / columns * 18;
                g.fill(x, y, x + 17, y + 17, 0xFF373737);
                g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
                g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
                g.renderItem(new ItemStack(items.get(i)), x + 1, y + 1);
            }
            g.pose().popPose();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.itemlooks")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Looks-" + System.currentTimeMillis(),
                    new LevelSettings("Item looks", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        int t = ++worldTicks;
        if (t >= 100) mc.getToasts().clear();
        switch (t) {
            case 104 -> onServer(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
            case 110 -> {
                com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
                onServer(mc, com.jayptucker.heroesevolved.story.bunker.CryoChamberService::release);
            }
            case 150 -> onServer(mc, p -> {
                ServerLevel world = p.getServer().overworld();
                for (int cx = (X - 16) >> 4; cx <= (X + 16) >> 4; cx++)
                    for (int cz = (Z - 16) >> 4; cz <= (Z + 16) >> 4; cz++) world.setChunkForced(cx, cz, true);
                world.setDayTime(3500);
                p.getAbilities().invulnerable = true;
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.removeAllEffects();
                p.getInventory().clearContent();
                p.teleportTo(world, X + 0.5, Y + 1.9, Z - 2.9, 0, 26);
                stage(p);
                System.out.println("ITEM_LOOKS staged in " + p.level().dimension().location() + " on " + p.level().getBlockState(BlockPos.containing(X, Y - 1, Z)));
            });
            case 230 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = true; work(mc); }
            case 250 -> pending = "looks-2-machines.png";
            case 260 -> stand(mc, X + 0.5, Y + 3.2, Z + 9.5, 180, 34);
            case 300 -> pending = "looks-3-machines-from-behind.png";
            case 305 -> { onServer(mc, p -> p.getServer().overworld().setDayTime(18000)); stand(mc, X + 0.5, Y + 1.9, Z - 2.9, 0, 26); }
            case 355 -> pending = "looks-4-machines-at-night.png";
            case 360 -> { onServer(mc, p -> p.getServer().overworld().setDayTime(3500)); mc.setScreen(new Grid()); }
            case 385 -> pending = "looks-1-every-item.png";
            case 390 -> mc.setScreen(null);
            default -> { }
        }
        if (t >= CLOSE - 20 && t < HANDS - 20) {
            int i = (t - CLOSE + 20) / 30, step = (t - CLOSE + 20) % 30;
            BlockPos p = at(i, true);
            if (step == 0) stand(mc, p.getX() + 1.3, p.getY() - .15, p.getZ() - 1.15, 26, 34);
            if (step == 20) pending = "looks-5-" + MACHINES[i] + ".png";
        } else if (t >= HANDS && t < SUITS) {
            int i = (t - HANDS) / 30, step = (t - HANDS) % 30;
            if (step == 0) {
                mc.options.hideGui = false;
                onServer(mc, p -> p.setItemInHand(InteractionHand.MAIN_HAND, item(HELD[i])));
                stand(mc, X + 0.5, Y, Z - 2.5, 180, 0);
            }
            if (step == 24) pending = "looks-6-held-" + HELD[i] + ".png";
        } else if (t == SUITS) {
            mc.options.hideGui = true;
            onServer(mc, p -> p.getInventory().clearContent());
            stand(mc, X + 0.5, Y, Z - 3.6, 180, 6);
        } else if (t == SUITS + 40) pending = "looks-7-suits.png";
        else if (t == END) {
            PreviewQuiet.check("ITEM_LOOKS", photos == EXPECTED, photos + " of " + EXPECTED + " photographs");
            PreviewQuiet.quit();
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
            System.out.println("ITEM_LOOKS_CAPTURE " + pending);
        } catch (Exception ex) {
            PreviewQuiet.report("ITEM_LOOKS FAIL: screenshot " + pending + " " + ex);
        }
        pending = null;
    }
}
