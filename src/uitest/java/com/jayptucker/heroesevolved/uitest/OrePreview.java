package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Helixite and lead ore beside vanilla ores in a wall of stone and deepslate (Trello #246: the ores must blend with the
 * rock round them): a wall face on, the same at an angle, in the dark (Helixite glows), and the four ores in the hotbar.
 * Superflat, 2400 blocks from spawn; screenshots go to build/ore-preview/screenshots.
 *
 * <pre>./gradlew runClient --init-script tools/ore-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class OrePreview {
    private static final int X = 2400, Y = -60, Z = 0;
    private static boolean started;
    private static int ticks, worldTicks, photos;
    private static String pending;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                action.accept(server.getPlayerList().getPlayer(mc.player.getUUID()));
            } catch (Throwable t) {
                PreviewQuiet.report("ORE_PREVIEW FAIL: server step threw " + t);
            }
        });
    }

    private static void stand(Minecraft mc, double x, double z, float yaw, float pitch) {
        onServer(mc, p -> p.teleportTo(p.serverLevel(), x, Y, z, yaw, pitch));
    }

    /** Two rows of stone over two of deepslate, nine wide, with ours set among vanilla's. */
    private static void stage(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int dx = -8; dx <= 8; dx++)
            for (int dz = -8; dz <= 8; dz++) level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.GRASS_BLOCK.defaultBlockState());
        Block[] stone = {Blocks.STONE, ModBlocks.HELIXITE_ORE.get(), Blocks.STONE, Blocks.IRON_ORE, SuitItems.LEAD_ORE.get(),
                Blocks.STONE, Blocks.COAL_ORE, ModBlocks.HELIXITE_ORE.get(), Blocks.STONE};
        Block[] deep = {Blocks.DEEPSLATE, ModBlocks.DEEPSLATE_HELIXITE_ORE.get(), Blocks.DEEPSLATE, Blocks.DEEPSLATE_IRON_ORE,
                SuitItems.DEEPSLATE_LEAD_ORE.get(), Blocks.DEEPSLATE, Blocks.DEEPSLATE_DIAMOND_ORE, SuitItems.DEEPSLATE_LEAD_ORE.get(),
                Blocks.DEEPSLATE};
        for (int i = 0; i < 9; i++) {
            int x = X - 4 + i;
            level.setBlockAndUpdate(new BlockPos(x, Y, Z + 4), deep[i].defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, Y + 1, Z + 4), deep[(i + 3) % 9].defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, Y + 2, Z + 4), stone[i].defaultBlockState());
            level.setBlockAndUpdate(new BlockPos(x, Y + 3, Z + 4), stone[(i + 4) % 9].defaultBlockState());
        }
        var inv = p.getInventory();
        inv.clearContent();
        inv.setItem(0, new ItemStack(ModItems.HELIXITE_ORE.get()));
        inv.setItem(1, new ItemStack(ModItems.DEEPSLATE_HELIXITE_ORE.get()));
        inv.setItem(2, new ItemStack(SuitItems.LEAD_ORE_ITEM.get()));
        inv.setItem(3, new ItemStack(SuitItems.DEEPSLATE_LEAD_ORE_ITEM.get()));
        inv.setItem(4, new ItemStack(net.minecraft.world.item.Items.IRON_ORE));
        inv.setItem(5, new ItemStack(net.minecraft.world.item.Items.DEEPSLATE_DIAMOND_ORE));
        inv.selected = 8; // an empty hand for the wall shots; the hotbar shot holds Helixite
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.ores")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Ores-" + System.currentTimeMillis(),
                    new LevelSettings("Ore preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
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
                world.setDayTime(6000);
                p.getAbilities().invulnerable = true;
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.removeAllEffects();
                stage(p);
                p.teleportTo(world, X + 0.5, Y, Z + 0.5, 0, -12);
                System.out.println("ORE_PREVIEW staged in " + p.level().dimension().location() + " on "
                        + p.level().getBlockState(p.blockPosition().below()));
            });
            case 200 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); stand(mc, X + 0.5, Z + 0.4, 0, -14); }
            case 240 -> pending = "ores-1-front.png";
            case 250 -> stand(mc, X - 2.5, Z + 1.6, -40, -10);
            case 290 -> pending = "ores-2-angle.png";
            case 300 -> stand(mc, X + 0.5, Z + 2.2, 0, -20);
            case 340 -> pending = "ores-3-close.png";
            case 350 -> onServer(mc, p -> p.getServer().overworld().setDayTime(18000));
            case 400 -> pending = "ores-4-night.png";
            case 410 -> {
                onServer(mc, p -> { p.getServer().overworld().setDayTime(6000); p.getInventory().selected = 0; });
                stand(mc, X + 0.5, Z + 0.4, 0, -14);
                mc.options.hideGui = false;
            }
            case 450 -> pending = "ores-5-hotbar.png";
            case 480 -> {
                PreviewQuiet.report("ORE_PREVIEW_RESULT " + (photos >= 5 ? "PASS" : "FAIL") + ": " + photos + " photos");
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
            System.out.println("ORE_CAPTURE " + pending);
        } catch (Exception ex) {
            PreviewQuiet.report("ORE_PREVIEW FAIL: screenshot " + pending + " " + ex);
        }
        pending = null;
    }
}
