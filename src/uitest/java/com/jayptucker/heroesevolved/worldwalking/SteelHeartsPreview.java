package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * The bearer's health bar (worldwalking/SteelHearts, client/SteelHeartsHud) in a real client: eight hearts and two of
 * steel, hurt, near death, with absorption, with hearts from another mod on top, after a death, and whole again. Run:
 * {@code ./gradlew runClient --init-script tools/steel-hearts-preview.init.gradle}, under a minute, and once more with
 * {@code "-PclientMods=<path to colorfulhearts...jar>"}: it draws the bar itself. Photographs in
 * {@code build/steel-hearts-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SteelHeartsPreview {
    private static final ResourceLocation MORE = ResourceLocation.fromNamespaceAndPath("heroesevolved", "preview_more_hearts");
    private static boolean started;
    private static int startup, age;
    private static String capture;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("steel hearts", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.steelhearts")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            PreviewQuiet.report("STEEL_BAR drawn by " + (ModList.get().isLoaded("colorfulhearts") ? "Colorful Hearts" : "the game"));
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(4);
            mc.resizeDisplay();
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("SteelHearts-" + System.currentTimeMillis(),
                    new LevelSettings("Steel Hearts Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        switch (age) {
            case 104 -> server(PrologueService::skip);
            case 120 -> server(p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                p.setHealth(20);
                PreviewQuiet.report("STEEL_SET " + Bearer.set(p.getServer(), p));
            });
            case 150 -> { check("STEEL_EIGHT", 16, 16, true, "eight hearts and two of steel"); capture = "1-eight-and-two.png"; }
            case 180 -> server(p -> p.hurt(p.damageSources().generic(), 8));
            case 184 -> capture = "2-hurt.png";
            case 188 -> capture = "2a-hurt.png";
            case 230 -> server(p -> p.setHealth(3));
            case 250 -> capture = "3-nearly-dead.png";
            case 260 -> server(p -> { p.setHealth(16); p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 60, 1)); });
            case 280 -> capture = "4-absorption.png";
            case 330 -> server(p -> {
                p.getAttribute(Attributes.MAX_HEALTH).addTransientModifier(new AttributeModifier(MORE, 8, AttributeModifier.Operation.ADD_VALUE));
                p.setHealth(24);
            });
            case 350 -> { check("STEEL_MORE", 24, 24, true, "hearts from elsewhere come on top, and the steel stays"); capture = "5-more-hearts.png"; }
            case 360 -> server(p -> p.setHealth(19));
            case 380 -> capture = "5a-more-hearts-hurt.png";
            case 390 -> server(p -> { p.getAttribute(Attributes.MAX_HEALTH).removeModifier(MORE); p.setHealth(16); });
            case 400 -> server(p -> p.hurt(p.damageSources().genericKill(), 1000));
            case 430 -> { PreviewQuiet.check("STEEL_DIED", !mc.player.isAlive(), "they died"); mc.player.respawn(); mc.setScreen(null); }
            case 470 -> { check("STEEL_AFTER_DEATH", 16, 16, true, "a new life begins with eight"); capture = "6-a-new-life.png"; }
            case 480 -> server(p -> Bearer.set(p.getServer(), null));
            case 500 -> server(p -> p.setHealth(20));
            case 520 -> { check("STEEL_GONE", 20, 20, false, "the console takes the shards out: ten again"); capture = "7-whole-again.png"; }
            case 530 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    private static void check(String name, float max, float health, boolean steel, String what) {
        var p = Minecraft.getInstance().player;
        PreviewQuiet.check(name, p.getMaxHealth() == max && p.getHealth() == health && SteelHearts.in(p) == steel, what + " (" + p.getHealth() + " of " + p.getMaxHealth() + ")");
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        capture = null;
    }
}
