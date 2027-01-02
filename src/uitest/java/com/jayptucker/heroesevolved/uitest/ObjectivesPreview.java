package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.client.ClientObjectives;
import com.jayptucker.heroesevolved.gui.screen.AdminScreen;
import com.jayptucker.heroesevolved.gui.screen.EffectsSettingsScreen;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * Photographs the Objectives (Trello #295): the toast, the tracker shut and opened out, its switch in Settings, the admin row. With {@code -PftbQuests=<mods folder>} it also opens FTB Quests' book on
 * the chapter {@code compat/ftbquests} wrote. Flag {@code heroes.preview.objectives}; shots in
 * {@code build/objectives-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ObjectivesPreview {
    private static final int PHOTOS = 8;
    private static boolean started, failed;
    private static int startup, age, photos;
    private static String capture;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> {
            try { task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id)); }
            catch (Throwable e) { e.printStackTrace(); check(false, "step at " + age + ": " + e); }
        });
    }

    private static void check(boolean ok, String what) {
        if (!ok) failed = true;
        PreviewQuiet.report("OBJECTIVES " + (ok ? "PASS " : "FAIL ") + what);
    }

    /** Moves the cursor to a corner so no quest's tooltip covers the book (preview only: dev names are Mojang's). */
    private static void cursor(Minecraft mc, double x, double y) {
        try {
            for (String name : new String[]{"xpos", "ypos"}) {
                var field = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(mc.mouseHandler, name.equals("xpos") ? x : y);
            }
        } catch (ReflectiveOperationException e) { PreviewQuiet.report("OBJECTIVES cursor not moved: " + e); }
    }

    private static boolean ftb() { return ModList.get().isLoaded("ftbquests"); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.objectives")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup > 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Objectives-" + System.currentTimeMillis(),
                    new LevelSettings("Objectives", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        ClientScreenTintState.clear();
        if (age < 300 || age > 330) mc.getToasts().clear();
        switch (age) {
            case 115 -> server(p -> {
                CryoChamberService.release(p);
                p.removeAllEffects();
                p.serverLevel().setDayTime(6000);
                p.teleportTo(p.serverLevel(), 180.5, -60, 120.5, 200, 10);
                p.connection.teleport(180.5, -60, 120.5, 200, 10);
                Objectives.reset(p);
                check(PlayerAbilityService.assignDormantAbility(p, ModAbilities.PYROKINESIS_ID), "a dormant gift is assigned");
            });
            // The hero menu opens before awakening, on the Team page; its frame must not name the dormant gift or wear its colours.
            case 135 -> mc.setScreen(com.jayptucker.heroesevolved.gui.screen.HeroScreen.opened());
            case 147 -> {
                var power = com.jayptucker.heroesevolved.gui.screen.HeroScreen.power();
                check(power != null && !power.unlocked(), "the gift is dormant on the client");
                check(com.jayptucker.heroesevolved.gui.screen.HeroScreen.theme() == com.jayptucker.heroesevolved.gui.MenuTheme.CLASSIC,
                        "a dormant gift leaves the old gold colours");
                capture = "00-menu-dormant.png";
            }
            case 152 -> {
                mc.setScreen(null);
                server(p -> {
                    PlayerAbilityService.unlockAbility(p, ModAbilities.PYROKINESIS_ID);
                    // Its awakening scene would hold the camera and hide the HUD (and ring the field with fire).
                    com.jayptucker.heroesevolved.intro.PowerIntroService.cancel(p);
                });
            }
            case 260 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.setScreen(null); }
            // An objective done: its toast with what it paid, then the tracker shut and opened out.
            case 280 -> {
                check(ClientObjectives.known(), "the objectives reached the client");
                check(ClientObjectives.state(Objectives.find("awaken")) == 1, "waking a gift is an objective done");
                mc.getToasts().clear();
            }
            case 300 -> server(p -> check(Objectives.complete(p, Objectives.COMBO), "a combo reports its objective"));
            case 318 -> capture = "01-toast.png";
            case 340 -> capture = "02-tracker.png";
            case 346 -> mc.options.keyPlayerList.setDown(true);
            case 364 -> capture = "03-tracker-opened.png";
            case 370 -> {
                mc.options.keyPlayerList.setDown(false);
                check(ClientObjectives.state(Objectives.find(Objectives.COMBO)) == 1, "the client has it done");
                server(p -> {
                    check(p.getInventory().countItem(net.minecraft.world.item.Items.EXPERIENCE_BOTTLE) == 16, "the reward is in the pack at once");
                    check(Objectives.track(p, "level_5"), "one can be followed");
                });
            }
            case 384 -> { check("level_5".equals(ClientObjectives.tracked()), "the client follows the one picked"); capture = "04-tracker-picked.png"; }
            case 400 -> mc.setScreen(new EffectsSettingsScreen(null));
            case 412 -> capture = "05-settings.png";
            case 420 -> mc.setScreen(null);
            case 440 -> { AdminScreen.showPlace("objectives"); server(AdminService::open); }
            case 462 -> capture = "06-admin-objectives.png";
            case 470 -> {
                mc.setScreen(null);
                if (ftb()) {
                    var file = mc.gameDirectory.toPath().resolve("config/ftbquests/quests/chapters/heroes_evolved.snbt");
                    check(Files.exists(file), "the FTB Quests chapter was written: " + file);
                    try {
                        Class<?> client = Class.forName("dev.ftb.mods.ftbquests.client.ClientQuestFile");
                        client.getMethod("openGui").invoke(null);
                    } catch (Throwable e) { check(false, "open FTB Quests' book: " + e); }
                }
            }
            // Opening a screen puts the cursor back in the middle, over a quest; move it after.
            case 490 -> { if (ftb()) cursor(mc, 4, 4); }
            case 500 -> {
                if (ftb()) capture = "07-ftb-quests.png";
                else { photos++; PreviewQuiet.report("OBJECTIVES no FTB Quests in this run (-PftbQuests=<mods folder> adds it)"); }
            }
            case 520 -> {
                mc.setScreen(null);
                boolean pass = photos >= PHOTOS && !failed;
                System.out.println("OBJECTIVES_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("OBJECTIVES FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(path.getParent());
            shot.writeToFile(path);
            photos++;
            System.out.println("OBJECTIVES_CAPTURE " + capture);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}
