package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.item.HaitianNecklaceItem;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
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
 * The Haitian's necklace (Trello #274): worn on the chest from the front, over a chestplate, held in the hand, and the
 * keys at the top left greyed out while it quiets the wearer's power, then live again once it is off. Staged 1900 blocks
 * from spawn. Screenshots go to build/necklace-preview/screenshots.
 *
 * <pre>./gradlew runClient --init-script tools/necklace-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NecklacePreview {
    private static final int X = 1900, Y = -60, Z = 0;
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void shot(String name) { pending = "necklace-" + name + ".png"; }

    private static void wear(ServerPlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HAITIAN_NECKLACE.get()));
        ModItems.HAITIAN_NECKLACE.get().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
        // Into the pack: it works from any slot, and the hand is free for the photograph.
        ItemStack worn = p.getMainHandItem().copy();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.getInventory().setItem(20, worn);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.necklace")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Necklace-" + System.currentTimeMillis(),
                    new LevelSettings("Necklace preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(78L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        int t = ++worldTicks;
        switch (t) {
            case 150 -> onServer(mc, p -> {
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
                    level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.PYROKINESIS_ID).unlock(ModAbilities.PYROKINESIS_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.PYROKINESIS_ID));
                PlayerProgressionService.setLevel(p, 6);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                p.teleportTo(level, X + 0.5, Y, Z + 0.5, 180, 8);
                wear(p);
            });
            case 170 -> { mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = true; mc.gui.getChat().clearMessages(false); }
            case 190 -> shot("1-worn-front");
            case 196 -> onServer(mc, p -> p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)));
            case 212 -> shot("2-worn-over-armour");
            case 216 -> onServer(mc, p -> {
                p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                p.setItemInHand(InteractionHand.MAIN_HAND, p.getInventory().getItem(20).copy());
                p.getInventory().setItem(20, ItemStack.EMPTY);
            });
            case 222 -> mc.options.setCameraType(CameraType.FIRST_PERSON);
            case 232 -> shot("3-held");
            case 236 -> { mc.options.hideGui = false; mc.gui.getChat().clearMessages(false); onServer(mc, p -> {
                ItemStack worn = p.getMainHandItem().copy();
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.getInventory().setItem(20, worn);
            }); }
            case 256 -> {
                mc.gui.getChat().clearMessages(false);
                shot("4-keys-quiet");
                onServer(mc, p -> PreviewQuiet.check("NECKLACE", Dampening.dampened(p) && HaitianNecklaceItem.worn(p),
                        "worn, the necklace quiets the wearer's power"));
            }
            case 260 -> onServer(mc, p -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, p.getInventory().getItem(20).copy());
                p.getInventory().setItem(20, ItemStack.EMPTY);
                ModItems.HAITIAN_NECKLACE.get().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            });
            case 280 -> { mc.gui.getChat().clearMessages(false); shot("5-keys-live"); }
            case 290 -> onServer(mc, p -> PreviewQuiet.check("NECKLACE", !Dampening.dampened(p), "taken off, the power answers again"));
            case 300 -> PreviewQuiet.quit();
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
            System.out.println("NECKLACE_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
