package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.PlayerGuidance;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.guidance.GuidanceData;
import com.jayptucker.heroesevolved.guidance.GuidanceService;
import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;

/**
 * Actual login sync, HUD receipt and the Tips button round trip over an integrated server connection; then the guide as a
 * book: no copy handed to a new player, several in the bunker's supply chest, Claire's own copy opened by using it, the
 * inventory's eclipse button and the Powers key held back until the gift wakes, and the button there once it has.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class GuidanceLivePreview {
    private static boolean started;
    private static int startup, age, step, stepTicks;
    private static volatile boolean receipt, disabled, restored;
    private static float leftBefore;
    private static String capture;

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.guidanceLive")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup > 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2); mc.resizeDisplay();
            mc.options.renderDistance().set(4);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Guidance-" + System.currentTimeMillis(),
                    new LevelSettings("Guidance Preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        age++;
        if (age == 104) server.execute(() -> com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(server.getPlayerList().getPlayer(id)));
        if (age == 120) {
            mc.options.hideGui = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
                p.setData(ModDataAttachments.GUIDANCE, GuidanceData.empty());
                GuidanceService.sync(p);
                p.teleportTo(server.overworld(), 150.5, -60, 150.5, 0, 8);
                server.overworld().setDayTime(6000);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            });
        }
        if (age < 140) return;
        if (age % 20 == 0) server.execute(() -> {
            var data = server.getPlayerList().getPlayer(id).getData(ModDataAttachments.GUIDANCE);
            receipt = data.hasSeen(GuidanceData.Hint.WELCOME);
            disabled = !data.enabled();
            restored = data.enabled() && receipt;
        });
        stepTicks++;
        if (step == 0 && receipt) { capture = "live-field-note"; step = 1; }
        // A note stays up through a jump (it once vanished on every jump and came back on landing), its time draining
        // along its foot.
        if (step == 2 && stepTicks == 5) { leftBefore = PlayerGuidance.left(); mc.player.jumpFromGround(); }
        if (step == 2 && stepTicks > 6 && !mc.player.onGround()) {
            float left = PlayerGuidance.left();
            boolean up = PlayerGuidance.showing(), draining = left > 0 && left < leftBefore;
            PreviewQuiet.report("GUIDANCE_LIVE a note stays up through a jump, its time draining " + (up && draining ? "PASS" : "FAIL")
                    + " (showing " + up + ", left " + leftBefore + " then " + left + ")");
            capture = "live-field-note-jumping"; step = 6;
        }
        if (step == 2 && stepTicks > 40) {
            PreviewQuiet.report("GUIDANCE_LIVE FAIL the player never left the ground to test a note through a jump");
            step = 7; stepTicks = 0;
        }
        if (step == 7 && stepTicks > 5) {
            mc.setScreen(new GuideScreen(null)); step = 3; stepTicks = 0;
        }
        if (step == 3 && stepTicks == 5) clickTips(mc);
        if (step == 3 && stepTicks > 5 && disabled && !PlayerGuidance.enabled()) { capture = "live-tips-disabled"; step = 4; }
        if (step == 5 && stepTicks == 5) clickTips(mc);
        if (step == 5 && stepTicks > 5 && restored && PlayerGuidance.enabled()) {
            PreviewQuiet.report("GUIDANCE_LIVE login, rendered receipt, disable and re-enable preserve history PASS");
            mc.setScreen(null); step = 8; stepTicks = 0;
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                var data = com.jayptucker.heroesevolved.story.bunker.BunkerData.get(server);
                int found = 0;
                var chest = com.jayptucker.heroesevolved.story.bunker.BunkerRadios.chest(data);
                if (chest != null && server.overworld().getBlockEntity(chest) instanceof net.minecraft.world.Container box)
                    for (int i = 0; i < box.getContainerSize(); i++)
                        if (box.getItem(i).is(com.jayptucker.heroesevolved.registry.ModItems.ACTIVATING_EVOLUTION.get())) found += box.getItem(i).getCount();
                boolean handed = p.getInventory().hasAnyMatching(stack -> stack.is(com.jayptucker.heroesevolved.registry.ModItems.ACTIVATING_EVOLUTION.get()));
                PreviewQuiet.report("GUIDANCE_LIVE a new player finds the book in the bunker rather than being handed one "
                        + (!handed && found >= com.jayptucker.heroesevolved.story.bunker.EvolutionBooks.SEVERAL ? "PASS" : "FAIL")
                        + " (in hand " + handed + ", supply chest " + found + ", Claire's left " + data.claireBook + ")");
                // Survival: the creative inventory never carries the eclipse button, so it would prove nothing.
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                p.getInventory().selected = 0;
                p.getInventory().setItem(0, com.jayptucker.heroesevolved.guidance.EvolutionBookItem.claires());
            });
        }
        // Before the gift wakes: no eclipse button in the inventory, and the Powers key opens nothing.
        if (step == 8 && stepTicks == 10) {
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        }
        if (step == 8 && stepTicks == 14) {
            PreviewQuiet.report("GUIDANCE_LIVE no hero-menu button in the inventory before awakening " + (skillsButton(mc) ? "FAIL" : "PASS"));
            capture = "live-inventory-dormant"; step = 9;
        }
        if (step == 10 && stepTicks == 2) {
            mc.setScreen(null);
            net.minecraft.client.KeyMapping.click(com.jayptucker.heroesevolved.input.ModKeyMappings.OPEN_POWERS.getKey());
        }
        if (step == 10 && stepTicks == 6) {
            PreviewQuiet.report("GUIDANCE_LIVE the Powers key opens nothing before awakening " + (mc.screen == null ? "PASS" : "FAIL " + mc.screen));
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        if (step == 10 && stepTicks == 12) {
            boolean book = mc.screen instanceof GuideScreen guide && guide.claires();
            PreviewQuiet.report("GUIDANCE_LIVE using Claire's copy opens the book with her lines " + (book ? "PASS" : "FAIL " + mc.screen));
            capture = "live-book-claire"; step = 11;
        }
        if (step == 12 && stepTicks == 2) {
            mc.setScreen(null);
            server.execute(() -> {
                var p = server.getPlayerList().getPlayer(id);
                com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.grantAbility(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            });
        }
        if (step == 12 && stepTicks == 30) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (step == 12 && stepTicks == 34) {
            PreviewQuiet.report("GUIDANCE_LIVE the hero-menu button is in the inventory once awake " + (skillsButton(mc) ? "PASS" : "FAIL"));
            capture = "live-inventory-awake"; step = 13;
        }
        if (step == 14 && stepTicks == 2) {
            mc.setScreen(null);
            net.minecraft.client.KeyMapping.click(com.jayptucker.heroesevolved.input.ModKeyMappings.OPEN_POWERS.getKey());
        }
        if (step == 14 && stepTicks == 6) {
            boolean menu = mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.PowersScreen;
            PreviewQuiet.report("GUIDANCE_LIVE the Powers key opens the hero menu once awake, with no Guide tab "
                    + (menu && java.util.Arrays.stream(com.jayptucker.heroesevolved.gui.screen.HeroScreen.tabs()).noneMatch(t -> t.name().equals("GUIDE")) ? "PASS" : "FAIL " + mc.screen));
            capture = "live-hero-menu-awake"; step = 15;
        }
        if (step == 16) PreviewQuiet.quit();
        if (age > 1200) { PreviewQuiet.report("GUIDANCE_LIVE FAIL timed out at step " + step); PreviewQuiet.quit(); }
    }

    /** Clicks the book's real Tips button where it was last drawn. */
    private static void clickTips(Minecraft mc) {
        if (!(mc.screen instanceof GuideScreen guide)) return;
        int[] at = guide.tipsButton();
        mc.screen.mouseClicked(at[0], at[1], 0);
    }

    /** Whether the open inventory shows the eclipse (hero menu) button: a visible image button besides the recipe book's. */
    private static boolean skillsButton(Minecraft mc) {
        if (!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inventory)) {
            PreviewQuiet.report("GUIDANCE_LIVE FAIL the survival inventory did not open: " + mc.screen);
            return false;
        }
        return inventory.children().stream().filter(child -> child instanceof net.minecraft.client.gui.components.ImageButton button && button.visible)
                .count() > 1;
    }

    @SubscribeEvent public static void rendered(RenderFrameEvent.Post e) {
        if (capture == null || !Boolean.getBoolean("heroes.preview.guidanceLive")) return;
        var mc = Minecraft.getInstance();
        try (var picture = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var directory = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(directory);
            picture.writeToFile(directory.resolve(capture + ".png"));
            if (step == 1) step = 2;
            if (step == 4) step = 5;
            if (step == 6) step = 7;
            if (step == 9 || step == 11 || step == 13 || step == 15) step++;
            stepTicks = 0;
        } catch (Exception error) { PreviewQuiet.report("GUIDANCE_LIVE capture FAIL " + error); }
        capture = null;
    }
}
