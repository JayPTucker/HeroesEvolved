package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.gui.screen.EffectsSettingsScreen;
import com.jayptucker.heroesevolved.gui.screen.KeyConflictScreen;
import com.jayptucker.heroesevolved.input.KeyConflicts;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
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
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The key clash pop-up ({@link KeyConflicts}, {@link KeyConflictScreen}): presses real keys through the keyboard
 * handler, clicks each choice and checks what it did, photographing every stage into
 * {@code build/keyclash-preview/screenshots/}. Flag {@code heroes.preview.keyclash}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class KeyClashPreview {
    private static boolean started;
    private static int startup, age;
    private static String capture;
    /** Step 4: one of our keys whose default another mod also uses, or null if none here does. */
    private static KeyMapping shared;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.keyclash"); }

    private static void key(int glfw, int action) {
        var mc = Minecraft.getInstance();
        mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), glfw, GLFW.glfwGetKeyScancode(glfw), action, 0);
    }

    private static boolean click(String startsWith) {
        if (!(Minecraft.getInstance().screen instanceof KeyConflictScreen screen)) return false;
        for (var child : screen.children())
            if (child instanceof Button b && b.getMessage().getString().startsWith(startsWith)) { b.onPress(); return true; }
        return false;
    }

    private static void check(boolean ok, String what) { PreviewQuiet.check("KEYCLASH", ok, what); }

    private static KeyConflictScreen open() {
        return Minecraft.getInstance().screen instanceof KeyConflictScreen s ? s : null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.options.renderDistance().set(4);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("KeyClash-" + System.currentTimeMillis(),
                    new LevelSettings("Key Clash Preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        KeyMapping hotbarLoad = mc.options.keyLoadHotbarActivator;
        PreviewQuiet.guard("key clash " + age, () -> {
            switch (age) {
                case 104 -> {
                    var id = mc.player.getUUID();
                    var server = mc.getSingleplayerServer();
                    server.execute(() -> com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(server.getPlayerList().getPlayer(id)));
                }
                case 130 -> {
                    mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
                    com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
                    for (KeyMapping m : mc.options.keyMappings) m.setToDefault();
                    KeyMapping.resetMapping();
                    ClientVisualSettings.KEY_CLASH_PROMPT.set(true);
                    ClientVisualSettings.KEPT_KEY_CLASHES.set(List.of());
                    mc.setScreen(null);
                    check(KeyConflicts.clash(ModKeyMappings.ABILITY_4, hotbarLoad), "ability key 4 (X) clashes with vanilla's Load Hotbar Activator by default");
                }
                // 1. Ability key 4 on X, shared with vanilla: ask, fire nothing, then free the key.
                case 140 -> key(GLFW.GLFW_KEY_X, GLFW.GLFW_PRESS);
                case 141 -> {
                    check(open() != null, "pressing X opens the key clash pop-up");
                    check(!ModKeyMappings.ABILITY_4.isDown() && !hotbarLoad.isDown() && !hotbarLoad.consumeClick(),
                            "neither action fires on the press that asks");
                    capture = "keyclash-1-ask.png";
                }
                case 145 -> key(GLFW.GLFW_KEY_X, GLFW.GLFW_RELEASE);
                case 150 -> check(click("Keep "), "the Keep button is there");
                case 152 -> {
                    check(hotbarLoad.isUnbound() && !ModKeyMappings.ABILITY_4.isUnbound(), "Keep unbinds the vanilla action and leaves ours on X");
                    check(open() != null && "DONE".equals(open().stage()), "the pop-up says what changed");
                    capture = "keyclash-2-freed.png";
                }
                case 156 -> mc.setScreen(null);
                case 160 -> key(GLFW.GLFW_KEY_X, GLFW.GLFW_PRESS);
                case 161 -> check(open() == null, "a freed key never asks again");
                case 163 -> key(GLFW.GLFW_KEY_X, GLFW.GLFW_RELEASE);
                // 2. Ability key 7 put on Q (vanilla Drop): choose a new key for ours.
                case 170 -> {
                    hotbarLoad.setToDefault();
                    ModKeyMappings.ABILITY_7.setKeyModifierAndCode(net.neoforged.neoforge.client.settings.KeyModifier.NONE,
                            InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Q));
                    KeyMapping.resetMapping();
                }
                case 172 -> key(GLFW.GLFW_KEY_Q, GLFW.GLFW_PRESS);
                case 173 -> check(open() != null, "pressing Q on ability key 7 asks (it shares Drop)");
                case 175 -> key(GLFW.GLFW_KEY_Q, GLFW.GLFW_RELEASE);
                case 180 -> check(click("Choose"), "the Choose button is there");
                case 182 -> {
                    check(open() != null && "LISTEN".equals(open().stage()), "Choose waits for a key");
                    capture = "keyclash-3-listen.png";
                }
                case 186 -> key(GLFW.GLFW_KEY_F8, GLFW.GLFW_PRESS);
                case 187 -> key(GLFW.GLFW_KEY_F8, GLFW.GLFW_RELEASE);
                case 190 -> {
                    check(ModKeyMappings.ABILITY_7.getKey().getValue() == GLFW.GLFW_KEY_F8, "ability key 7 moved to F8");
                    check(mc.options.keyDrop.getKey().getValue() == GLFW.GLFW_KEY_Q, "Drop stays on Q");
                    check(open() != null && "DONE".equals(open().stage()), "a free new key ends the question");
                    capture = "keyclash-4-moved.png";
                }
                case 194 -> mc.setScreen(null);
                // 3. Ability key 7 back on Q: keep both, and never be asked about that pair again.
                case 200 -> {
                    ModKeyMappings.ABILITY_7.setKeyModifierAndCode(net.neoforged.neoforge.client.settings.KeyModifier.NONE,
                            InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_Q));
                    KeyMapping.resetMapping();
                }
                case 202 -> key(GLFW.GLFW_KEY_Q, GLFW.GLFW_PRESS);
                case 203 -> check(open() != null, "Q asks again once ability key 7 is back on it");
                case 205 -> key(GLFW.GLFW_KEY_Q, GLFW.GLFW_RELEASE);
                case 208 -> check(click("Keep both"), "the Keep both button is there");
                case 210 -> capture = "keyclash-5-kept.png";
                case 214 -> mc.setScreen(null);
                case 218 -> key(GLFW.GLFW_KEY_Q, GLFW.GLFW_PRESS);
                case 219 -> check(open() == null && !ClientVisualSettings.KEPT_KEY_CLASHES.get().isEmpty(), "a kept pair never asks again");
                case 221 -> key(GLFW.GLFW_KEY_Q, GLFW.GLFW_RELEASE);
                // 4. Any of our default keys that another mod here (Simple Voice Chat, TaCZ) also uses, as players meet it.
                case 230 -> {
                    shared = java.util.Arrays.stream(ModKeyMappings.all())
                            .filter(m -> m != ModKeyMappings.ABILITY_7 && !m.isUnbound() && !KeyConflicts.rivals(m).isEmpty())
                            .findFirst().orElse(null);
                    PreviewQuiet.report("KEYCLASH shared default " + (shared == null ? "none" : shared.getName() + " with "
                            + KeyConflicts.rivals(shared).stream().map(KeyMapping::getName).toList()));
                    if (shared != null) key(shared.getKey().getValue(), GLFW.GLFW_PRESS);
                }
                case 231 -> {
                    if (shared != null) {
                        check(open() != null, "a shared default key asks about what shares it");
                        capture = "keyclash-6-shared-default.png";
                    }
                }
                case 233 -> { if (shared != null) key(shared.getKey().getValue(), GLFW.GLFW_RELEASE); }
                case 240 -> mc.setScreen(null);
                // 5. Settings has the switch; turned off, nothing asks.
                case 244 -> mc.setScreen(new EffectsSettingsScreen(null));
                case 248 -> capture = "keyclash-7-settings.png";
                case 252 -> {
                    mc.setScreen(null);
                    ClientVisualSettings.KEY_CLASH_PROMPT.set(false);
                }
                case 258 -> {
                    ModKeyMappings.ABILITY_6.setKeyModifierAndCode(net.neoforged.neoforge.client.settings.KeyModifier.NONE,
                            InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_T));
                    KeyMapping.resetMapping();
                    key(GLFW.GLFW_KEY_T, GLFW.GLFW_PRESS);
                }
                case 259 -> check(!(mc.screen instanceof KeyConflictScreen), "switched off, a clash never asks");
                case 262 -> {
                    mc.setScreen(null);
                    key(GLFW.GLFW_KEY_T, GLFW.GLFW_RELEASE);
                    for (KeyMapping m : mc.options.keyMappings) m.setToDefault();
                    KeyMapping.resetMapping();
                    ClientVisualSettings.KEY_CLASH_PROMPT.set(true);
                    ClientVisualSettings.KEPT_KEY_CLASHES.set(List.of());
                }
                case 270 -> PreviewQuiet.quit();
                default -> { }
            }
        });
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("KEYCLASH_CAPTURE " + capture);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        capture = null;
    }
}
