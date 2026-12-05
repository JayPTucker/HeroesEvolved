package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.input.KeyConflicts;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Asked the first time a player presses one of our keys that another action shares ({@link KeyConflicts}): free the
 * key for ours (the others become unbound), pick a new key for ours, or keep both and stop asking. Closing it decides
 * nothing; the next press asks again.
 */
public final class KeyConflictScreen extends Screen {
    private static final int PANEL_WIDTH = 300;
    private static final int GOLD = 0xFFFFD27A, TEXT = 0xFFFFD7DC, MUTED = 0xFFB89A9F;

    private enum Stage { ASK, LISTEN, DONE }

    private final KeyMapping ours;
    private List<KeyMapping> rivals;
    private Stage stage = Stage.ASK;
    private Component done = Component.empty();
    private final List<FormattedCharSequence> body = new ArrayList<>();
    private final List<Integer> colours = new ArrayList<>();
    private int panelTop, panelHeight;

    public KeyConflictScreen(KeyMapping ours, List<KeyMapping> rivals) {
        super(Component.translatable("keyclash.heroesevolved.title"));
        this.ours = ours;
        this.rivals = List.copyOf(rivals);
    }

    private Component ourName() {
        return Component.translatable(ours.getName());
    }

    private Component ourKey() {
        return ours.getTranslatedKeyMessage();
    }

    @Override
    protected void init() {
        int inner = PANEL_WIDTH - 32;
        body.clear();
        colours.clear();
        switch (stage) {
            case ASK -> {
                say(Component.translatable("keyclash.heroesevolved.shared", ourName(), ourKey()), TEXT, inner);
                for (KeyMapping other : rivals)
                    say(Component.translatable("keyclash.heroesevolved.rival",
                            Component.translatable(other.getName()), Component.translatable(other.getCategory())), GOLD, inner);
                say(Component.empty(), TEXT, inner);
                say(Component.translatable("keyclash.heroesevolved.both_fire"), MUTED, inner);
            }
            case LISTEN -> say(Component.translatable("keyclash.heroesevolved.listen", ourName()), TEXT, inner);
            case DONE -> say(done, TEXT, inner);
        }
        int buttons = switch (stage) { case ASK -> 4; case LISTEN, DONE -> 1; };
        panelHeight = 30 + body.size() * 11 + 10 + buttons * 24 + 6;
        panelTop = (height - panelHeight) / 2;
        int left = (width - PANEL_WIDTH) / 2 + 16, y = panelTop + 30 + body.size() * 11 + 10;

        switch (stage) {
            case ASK -> {
                addRenderableWidget(Button.builder(Component.translatable("keyclash.heroesevolved.keep_ours", ourKey(), ourName()),
                        b -> {
                            KeyConflicts.unbindRivals(rivals);
                            finish(Component.translatable("keyclash.heroesevolved.done_freed", ourKey(), ourName()));
                        }).bounds(left, y, inner, 20).build());
                addRenderableWidget(Button.builder(Component.translatable("keyclash.heroesevolved.change_ours", ourName()),
                        b -> { stage = Stage.LISTEN; rebuildWidgets(); }).bounds(left, y + 24, inner, 20).build());
                addRenderableWidget(Button.builder(Component.translatable("keyclash.heroesevolved.keep_both"),
                        b -> {
                            KeyConflicts.keepBoth(ours, rivals);
                            finish(Component.translatable("keyclash.heroesevolved.done_kept", ourKey()));
                        }).bounds(left, y + 48, inner, 20).build());
                int half = (inner - 4) / 2;
                addRenderableWidget(Button.builder(Component.translatable("keyclash.heroesevolved.all_keys"),
                        b -> minecraft.setScreen(new KeyBindsScreen(null, minecraft.options))).bounds(left, y + 72, half, 20).build());
                addRenderableWidget(Button.builder(Component.translatable("keyclash.heroesevolved.later"),
                        b -> onClose()).bounds(left + inner - half, y + 72, half, 20).build());
            }
            case LISTEN -> addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL,
                    b -> { stage = Stage.ASK; rebuildWidgets(); }).bounds(left + inner / 2 - 50, y, 100, 20).build());
            case DONE -> addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,
                    b -> onClose()).bounds(left + inner / 2 - 50, y, 100, 20).build());
        }
    }

    private void say(Component text, int colour, int room) {
        List<FormattedCharSequence> lines = font.split(text, room);
        if (lines.isEmpty()) lines = List.of(FormattedCharSequence.EMPTY);
        for (FormattedCharSequence line : lines) { body.add(line); colours.add(colour); }
    }

    private void finish(Component message) {
        done = message;
        stage = Stage.DONE;
        rebuildWidgets();
    }

    /** Ours now sits on {@code key}: done if nothing else is there, otherwise ask about the new key's company. */
    private void chosen(InputConstants.Key key) {
        KeyConflicts.rebind(ours, key);
        rivals = KeyConflicts.rivals(ours);
        if (rivals.isEmpty()) finish(Component.translatable("keyclash.heroesevolved.done_moved", ourName(), ourKey()));
        else { stage = Stage.ASK; rebuildWidgets(); }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (stage == Stage.LISTEN) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { stage = Stage.ASK; rebuildWidgets(); return true; }
            InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
            // A modifier alone waits for the key it goes with; released alone, it is the key (see keyReleased).
            if (!net.neoforged.neoforge.client.settings.KeyModifier.isKeyCodeModifier(key)) chosen(key);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (stage == Stage.LISTEN) {
            InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
            if (net.neoforged.neoforge.client.settings.KeyModifier.isKeyCodeModifier(key)) chosen(key);
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        // Middle and side buttons can be chosen; left clicks still press Cancel, right clicks do nothing.
        if (stage == Stage.LISTEN && button >= GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            chosen(InputConstants.Type.MOUSE.getOrCreate(button));
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x60000000);
        int left = (width - PANEL_WIDTH) / 2;
        g.fill(left - 1, panelTop - 1, left + PANEL_WIDTH + 1, panelTop + panelHeight + 1, 0xFF6B101D);
        g.fill(left, panelTop, left + PANEL_WIDTH, panelTop + panelHeight, 0xFF16090D);
        g.drawCenteredString(font, title, width / 2, panelTop + 12, GOLD);
        for (int i = 0; i < body.size(); i++)
            g.drawString(font, body.get(i), left + 16, panelTop + 30 + i * 11, colours.get(i), false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // The panel draws its own backdrop.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** For previews: the stage's name. */
    public String stage() {
        return stage.name();
    }
}
