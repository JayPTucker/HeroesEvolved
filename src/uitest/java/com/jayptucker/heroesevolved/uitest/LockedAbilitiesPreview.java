package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * Locked abilities in the hero menu, photographed in a real world: a Level 1 Pyrokinetic's HUD, Loadout and Build
 * (a locked move clicked, a key clicked with it selected, a locked skill and a class opened in the card), then the same
 * pages at Level 10 with a class chosen. Run with
 * {@code ./gradlew runClient --init-script tools/locked-preview.init.gradle}; shots land in
 * {@code build/locked-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class LockedAbilitiesPreview {
    private static final String POWER = "pyrokinesis";
    private static final int PHOTOS = 14;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static String keyEightBefore;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.locked"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("LOCKED_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "locked-" + name + ".png"; }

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
            mc.createWorldOpenFlows().createFreshLevel("Locked-" + System.currentTimeMillis(),
                    new LevelSettings("Locked abilities preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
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
                p.setGameMode(GameType.SURVIVAL);
                PlayerAbilityService.grantAbility(p, ModAbilities.PYROKINESIS_ID);
                PlayerProgressionService.setPowerLevel(p, 1);
                PlayerPowerSyncService.sync(p);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                var world = p.getServer().overworld();
                world.setDayTime(6000);
                world.setWeatherParameters(24000, 0, false, false);
                // Well away from spawn and the bunker.
                p.teleportTo(world, 140.5, -60, 90.5, 30, 10);
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 170);
    }

    /** Where the Loadout list's row {@code index} and key chip {@code key} are, as PowersScreen lays them out. */
    private static int left(int w) { return Math.max(6, (w - Math.min(w - 12, 560)) / 2); }
    private static int listW(int w) { return Math.min(250, (int) (Math.min(w - 12, 560) * 0.55F)); }
    private static double[] row(PowersScreen s, int index) { return new double[] {left(s.width) + 40, 48 + 12 + index * 24 + 10}; }
    private static double[] keyChip(PowersScreen s, int key) {
        int w = s.width, x = left(w), rx = x + listW(w) + 8, rw = left(w) + Math.min(w - 12, 560) - rx;
        int bottom = s.height - 24 - 4, detailBottom = bottom - (2 * 26 + 14) - 6, ky = detailBottom + 6 + 14;
        int slotW = (rw - 9) / 4;
        return new double[] {rx + ((key - 1) % 4) * (slotW + 3) + slotW / 2.0, ky + ((key - 1) / 4) * 25 + 12};
    }

    /** The Loadout row of the first core ability the server reports locked, or -1. */
    private static int firstLockedRow() {
        var ability = AbilityRegistry.ABILITIES.get(ModAbilities.PYROKINESIS_ID);
        int index = 0;
        for (AbilitySlot slot : AbilitySlot.values()) {
            if (ability.actions().get(slot) == null) continue;
            var entry = ClientLoadout.entry(Loadout.base(slot));
            if (entry != null && !entry.unlocked()) return index;
            index++;
        }
        return -1;
    }

    private static PowersScreen powers(Minecraft mc) {
        if (!(mc.screen instanceof PowersScreen)) mc.setScreen(new PowersScreen());
        return (PowersScreen) mc.screen;
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            // ---- Level 1: the HUD's keys ----
            case 0 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.options.hideGui = false; mc.setScreen(null); }
            // ---- Level 1: Loadout ----
            case 26 -> powers(mc).page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.LOADOUT);
            case 40 -> shot("02-level1-loadout");
            case 44 -> {
                int locked = firstLockedRow();
                PreviewQuiet.check("LOCKED_PREVIEW", locked >= 0, "a Level 1 Pyrokinetic has a locked core ability");
                if (locked >= 0) { double[] at = row(powers(mc), locked); powers(mc).mouseClicked(at[0], at[1], 0); }
            }
            case 52 -> shot("03-level1-locked-selected");
            case 56 -> server(mc, p -> keyEightBefore = Loadout.binding(SkillTreeService.build(p, ModAbilities.PYROKINESIS_ID), 8));
            case 60 -> { double[] at = keyChip(powers(mc), 8); powers(mc).mouseClicked(at[0], at[1], 0); }
            case 80 -> server(mc, p -> PreviewQuiet.check("LOCKED_PREVIEW",
                    Loadout.binding(SkillTreeService.build(p, ModAbilities.PYROKINESIS_ID), 8).equals(keyEightBefore),
                    "clicking a key with a locked ability selected leaves the key as it was"));
            // ---- Level 1: Build ----
            case 84 -> powers(mc).keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0, 0);
            case 96 -> shot("04-level1-build");
            case 98 -> SkillCatalog.nodes(POWER).stream().filter(n -> PowerLevels.levelForTier(n.level()) > 1).findFirst()
                    .ifPresent(n -> powers(mc).select(n.id()));
            case 108 -> shot("05-level1-locked-skill");
            case 110 -> SkillCatalog.nodes(POWER).stream().filter(n -> n.prerequisite().isEmpty() && !n.innate()).findFirst()
                    .ifPresent(n -> powers(mc).select(n.id()));
            case 120 -> shot("06-level1-root-no-class");
            case 122 -> { List<SkillCatalog.Node> styles = SkillCatalog.styles(POWER); if (!styles.isEmpty()) powers(mc).select(styles.getFirst().id()); }
            case 132 -> shot("07-level1-class");
            // The HUD's keys, after the waking's blackout has long cleared.
            case 133 -> mc.setScreen(null);
            case 146 -> shot("01-level1-hud");
            // ---- Level 10, Offense chosen ----
            case 150 -> server(mc, p -> {
                PlayerProgressionService.setPowerLevel(p, 10);
                List<SkillCatalog.Node> styles = SkillCatalog.styles(POWER);
                if (!styles.isEmpty()) SkillTreeService.purchase(p, styles.getFirst().id());
                PlayerPowerSyncService.sync(p);
            });
            case 160 -> powers(mc).page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.LOADOUT);
            case 170 -> shot("08-level10-loadout");
            case 172 -> { int locked = firstLockedRow(); if (locked >= 0) { double[] at = row(powers(mc), locked); powers(mc).mouseClicked(at[0], at[1], 0); } }
            case 180 -> shot("09-level10-still-locked");
            case 182 -> powers(mc).keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0, 0);
            case 186 -> SkillCatalog.nodes(POWER).stream().filter(n -> n.prerequisite().isEmpty() && !n.innate()).findFirst()
                    .ifPresent(n -> powers(mc).select(n.id()));
            case 196 -> shot("10-level10-build");
            case 198 -> SkillCatalog.nodes(POWER).stream().filter(n -> PowerLevels.levelForTier(n.level()) > 10).findFirst()
                    .ifPresent(n -> powers(mc).select(n.id()));
            case 208 -> shot("11-level10-locked-skill");
            case 210 -> SkillCatalog.nodes(POWER).stream().filter(n -> n.signature()).findFirst()
                    .ifPresent(n -> powers(mc).select(n.id()));
            case 220 -> shot("12-level10-signature");
            case 222 -> mc.setScreen(null);
            case 240 -> shot("13-level10-hud");
            // ---- Level 20: nothing left locked ----
            case 244 -> server(mc, p -> { PlayerProgressionService.setPowerLevel(p, 19); PlayerPowerSyncService.sync(p); });
            case 270 -> powers(mc).page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.BUILD);
            case 284 -> shot("14-level19-build");
            case 286 -> PreviewQuiet.check("LOCKED_PREVIEW", firstLockedRow() < 0, "nothing in the core kit is locked at Level 19");
            case 300 -> {
                System.out.println("LOCKED_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("LOCKED_PREVIEW FAIL only " + photos + " photos");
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
            System.out.println("LOCKED_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("LOCKED_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
