package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.gui.MenuTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-player comfort settings for power effects: camera shake, flashes,
 * cold fog, photosensitivity, holes torn in the clouds and where the ability keys sit. Only affects what this player sees.
 */
public final class EffectsSettingsScreen extends Screen {
    private static final double[] STEPS = {1.0D, 0.75D, 0.5D, 0.25D, 0.0D};
    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_HEIGHT = 350;
    /** Where the ability keys can start, down from the top-left corner (hudKeysY), for a pack whose other mods draw there. */
    private static final int[] KEY_ROWS = {8, 40, 72, 104};

    private final Screen parent;

    public EffectsSettingsScreen(Screen parent) {
        super(Component.literal("Effects Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        int x = left + 20;
        int buttonWidth = PANEL_WIDTH - 40;

        addRenderableWidget(cycle(x, top + 34, buttonWidth, "Camera shake",
                ClientVisualSettings.SHAKE, 0.0D));
        addRenderableWidget(cycle(x, top + 58, buttonWidth, "Screen flashes",
                ClientVisualSettings.FLASH, 0.0D));
        addRenderableWidget(cycle(x, top + 82, buttonWidth, "Cold fog",
                ClientVisualSettings.FOG, 0.25D));
        addRenderableWidget(Button.builder(reduceLabel(), button -> {
                    ClientVisualSettings.REDUCE_FLASHING.set(!ClientVisualSettings.REDUCE_FLASHING.get());
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(reduceLabel());
                })
                .bounds(x, top + 106, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(limbsLabel(), button -> {
                    ClientVisualSettings.SEVERED_LIMBS.set(!ClientVisualSettings.SEVERED_LIMBS.get());
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(limbsLabel());
                })
                .bounds(x, top + 130, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(ultimateLabel(), button -> {
                    ClientVisualSettings.ULTIMATE_CAMERA.set(!ClientVisualSettings.ULTIMATE_CAMERA.get());
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(ultimateLabel());
                })
                .bounds(x, top + 154, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(clashLabel(), button -> {
                    boolean on = !ClientVisualSettings.KEY_CLASH_PROMPT.get();
                    ClientVisualSettings.KEY_CLASH_PROMPT.set(on);
                    // Switching it back on asks again about every pair kept before.
                    if (on) ClientVisualSettings.KEPT_KEY_CLASHES.set(java.util.List.of());
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(clashLabel());
                })
                .bounds(x, top + 178, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(cloudsLabel(), button -> {
                    ClientVisualSettings.CLOUD_HOLES.set(!ClientVisualSettings.CLOUD_HOLES.get());
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(cloudsLabel());
                })
                .bounds(x, top + 202, buttonWidth, 20)
                .build());
        addRenderableWidget(Button.builder(voiceLabel(), button -> {
                    ClientVisualSettings.SYLAR_VOICE.set(!ClientVisualSettings.SYLAR_VOICE.get());
                    ClientVisualSettings.SPEC.save();
                    com.jayptucker.heroesevolved.network.VoiceConsentPayload.send();
                    button.setMessage(voiceLabel());
                })
                .bounds(x, top + 226, buttonWidth, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "If the server allows it, Sylar may speak to others in a few words you really said lately, while he"
                                + " wears your face. Kept in the server's memory only, never saved. Off by default.")))
                .build());

        addRenderableWidget(Button.builder(keysLabel(), button -> {
                    int now = ClientVisualSettings.HUD_KEYS_Y.get(), next = KEY_ROWS[0];
                    for (int row : KEY_ROWS) if (row > now) { next = row; break; }
                    ClientVisualSettings.HUD_KEYS_Y.set(next);
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(keysLabel());
                })
                .bounds(x, top + 250, buttonWidth, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "Move the ability keys and rings down if another mod draws in the top-left corner. The stamina"
                                + " bar, Simple Voice Chat's group heads and FTB Ultimine's panel make room by themselves.")))
                .build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(left + PANEL_WIDTH / 2 - 40, top + PANEL_HEIGHT - 28, 80, 20)
                .build());
    }

    private static Component keysLabel() {
        int y = ClientVisualSettings.HUD_KEYS_Y.get();
        return Component.literal("Ability keys: " + (y <= KEY_ROWS[0] ? "Top-left corner" : "Moved down " + (y - KEY_ROWS[0])));
    }

    private static Component voiceLabel() {
        return Component.literal("Let Sylar copy my voice: " + (ClientVisualSettings.SYLAR_VOICE.get() ? "Yes" : "No"));
    }

    private static Component ultimateLabel() {
        return Component.literal("Ultimate camera: " + (ClientVisualSettings.ULTIMATE_CAMERA.get() ? "Cinematic" : "Your own eyes"));
    }

    private static Component clashLabel() {
        return Component.literal("Key clash pop-up: " + (ClientVisualSettings.KEY_CLASH_PROMPT.get() ? "Ask" : "Off"));
    }

    private static Component cloudsLabel() {
        return Component.literal("Holes in the clouds: " + (ClientVisualSettings.CLOUD_HOLES.get() ? "Torn" : "Off"));
    }

    private static Component limbsLabel() {
        return Component.literal("Severed limbs: " + (ClientVisualSettings.SEVERED_LIMBS.get() ? "Bone and flesh" : "Fade only"));
    }

    /** A button that steps a 0-100% setting down through fixed values. */
    private static Button cycle(
            int x,
            int y,
            int width,
            String name,
            ModConfigSpec.DoubleValue value,
            double minimum
    ) {
        return Button.builder(label(name, value.get()), button -> {
                    double next = next(value.get(), minimum);
                    value.set(next);
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(label(name, next));
                })
                .bounds(x, y, width, 20)
                .build();
    }

    private static double next(double current, double minimum) {
        for (double step : STEPS) {
            if (step < current - 0.001D && step >= minimum) {
                return step;
            }
        }
        return STEPS[0];
    }

    private static Component label(String name, double value) {
        return Component.literal(name + ": " + (value <= 0.0D
                ? "Off" : Math.round(value * 100) + "%"));
    }

    private static Component reduceLabel() {
        return Component.literal("Reduce flashing: " + (ClientVisualSettings.REDUCE_FLASHING.get()
                ? "On" : VisualComfort.reduceFlashing() ? "On (Minecraft setting)" : "Off"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x60000000);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        // In the hero menu's colours for your power, like the pages beside it.
        MenuTheme theme = HeroScreen.theme();
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, theme.settingsEdge());
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, theme.settingsPanel());
        graphics.fill(left, top, left + PANEL_WIDTH, top + 1, theme.accent());
        graphics.drawCenteredString(font, title, width / 2, top + 12, theme.accent());
        graphics.drawCenteredString(font, Component.literal(
                        "Only changes this computer, but for your voice. Click to cycle."),
                width / 2, top + 278, theme.muted());
        graphics.drawCenteredString(font, Component.literal(
                        "Minecraft's Hide Lightning Flashes and Distortion"),
                width / 2, top + 290, theme.dim());
        graphics.drawCenteredString(font, Component.literal(
                        "Effects options are respected too."),
                width / 2, top + 300, theme.dim());
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The panel draws its own backdrop.
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
