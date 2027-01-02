package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.ability.PowerResources.Resource;
import com.jayptucker.heroesevolved.client.PlayerGuidance;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.gui.MenuTheme;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-player comfort settings for power effects: camera shake, flashes,
 * cold fog, photosensitivity, how far a runner's view bends, holes torn in the clouds, where the ability keys sit, the panel that says what to do next, the tips and the way to the key bindings. Only affects what this player sees.
 */
public final class EffectsSettingsScreen extends Screen {
    private static final double[] STEPS = {1.0D, 0.75D, 0.5D, 0.25D, 0.0D};
    /** A row and the gap under it, the title above them, and the Done button below. */
    private static final int ROW = 24, HEAD = 34, FOOT = 36, MARGIN = 20, GAP = 6;
    private static final int COLUMN = 220, NARROW = 172;
    private static final Component NOTE = Component.literal("Only for this computer, but for your voice and the tips."),
            VANILLA = Component.literal("Minecraft's Hide Lightning Flashes and Distortion Effects options are respected too.");
    /** Where the ability keys can start, down from the top-left corner (hudKeysY), for a pack whose other mods draw there. */
    private static final int[] KEY_ROWS = {8, 40, 72, 104};

    private final Screen parent;
    private int panelWidth, panelHeight, notes;

    public EffectsSettingsScreen(Screen parent) {
        super(Component.literal("Effects Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // Laid out at the end, once it is known how many there are.
        int x = 0, top = 0, buttonWidth = COLUMN;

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

        addRenderableWidget(toggle(x, top + 262, buttonWidth, "What to do next", ClientVisualSettings.QUEST_PANEL, "On screen", "Hidden",
                "The panel on the right of the screen: what to do next, and which way it is."));

        // The tips are saved with the character on the server, not in this computer's settings like the rest.
        Button tips = Button.builder(tipsLabel(), button -> { PlayerGuidance.toggle(); button.setMessage(tipsLabel()); })
                .bounds(x, top + 266, buttonWidth, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "The small cards that explain a control the first time it matters. Each comes up once. Turning them on again doesn't repeat any.")))
                .build();
        tips.active = PlayerGuidance.known();
        addRenderableWidget(tips);
        addRenderableWidget(Button.builder(Component.literal("Key bindings..."), button ->
                        minecraft.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(this, minecraft.options)))
                .bounds(x, top + 270, buttonWidth, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                        "Every key Minecraft and its mods use. Ours are under Heroes Evolved. Ability keys 6 to 8 start with none.")))
                .build());

        Button speed = cycle(x, top + 274, buttonWidth, "Speed view", ClientVisualSettings.SPEED_VIEW, 0.0D);
        speed.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                "Redshift: how much the world bends toward where you run. Turn it down if it makes you feel sick. Off, the"
                        + " view stays straight and only its edges redden, so you can still read your speed.")));
        addRenderableWidget(speed);
        // Vibe's beat: only for whoever has one to keep.
        if (ClientPowerState.holds(Resource.BANDS)) {
            addRenderableWidget(toggle(x, top + 298, buttonWidth, "Beat window", ClientVisualSettings.BEAT_WIDER, "Wider", "Normal",
                    "Vibe: how long you have to strike as the ring lands. Wider gives you half as long again."));
            addRenderableWidget(toggle(x, top + 322, buttonWidth, "Beat ring", ClientVisualSettings.BEAT_LARGER, "Larger", "Normal",
                    "Vibe: draws the ring that closes on a foe larger and bolder."));
            addRenderableWidget(toggle(x, top + 346, buttonWidth, "Beat tick", ClientVisualSettings.BEAT_TICK, "On", "Off",
                    "Vibe: a soft tick you can hear as the ring lands."));
            addRenderableWidget(toggle(x, top + 370, buttonWidth, "Door on a jump", ClientVisualSettings.STRIDE, "On", "Off",
                    "Vibe: while you sprint, a ring closes round your feet, and a jump as it lands opens a door ahead of you. Off, a jump is only a jump."));
        }
        layOut();
    }

    /** One column of settings, or two where the window is too short for one (1080p at GUI scale 3 is 360 high). */
    private void layOut() {
        java.util.List<net.minecraft.client.gui.components.AbstractWidget> settings = children().stream()
                .filter(c -> c instanceof net.minecraft.client.gui.components.AbstractWidget)
                .map(c -> (net.minecraft.client.gui.components.AbstractWidget) c).toList();
        for (int columns = 1; columns <= 2; columns++) {
            int column = columns == 1 ? COLUMN : Math.min(NARROW, (width - 2 * MARGIN - GAP - 4) / 2), rows = (settings.size() + columns - 1) / columns;
            panelWidth = 2 * MARGIN + columns * column + (columns - 1) * GAP;
            notes = HEAD + rows * ROW + 4;
            panelHeight = notes + noteLines().size() * 10 + FOOT;
            if (columns == 1 && panelHeight > height - 4) continue;
            int left = (width - panelWidth) / 2, top = (height - panelHeight) / 2;
            for (int i = 0; i < settings.size(); i++) {
                settings.get(i).setX(left + MARGIN + i / rows * (column + GAP));
                settings.get(i).setY(top + HEAD + i % rows * ROW);
                settings.get(i).setWidth(column);
            }
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                    .bounds(width / 2 - 40, top + panelHeight - 28, 80, 20)
                    .build());
            return;
        }
    }

    /** The two notes under the settings, broken where the panel ends. */
    private java.util.List<net.minecraft.util.FormattedCharSequence> noteLines() {
        java.util.List<net.minecraft.util.FormattedCharSequence> lines = new java.util.ArrayList<>(font.split(NOTE, panelWidth - 16));
        lines.addAll(font.split(VANILLA, panelWidth - 16));
        return lines;
    }

    private static Component keysLabel() {
        int y = ClientVisualSettings.HUD_KEYS_Y.get();
        return Component.literal("Ability keys: " + (y <= KEY_ROWS[0] ? "Top-left corner" : "Moved down " + (y - KEY_ROWS[0])));
    }

    private static Component tipsLabel() { return Component.literal("Tips: " + (PlayerGuidance.enabled() ? "On" : "Off")); }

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

    /** A button for a setting that is one thing or the other. */
    private static Button toggle(int x, int y, int width, String name, ModConfigSpec.BooleanValue value, String on, String off, String help) {
        java.util.function.Supplier<Component> label = () -> Component.literal(name + ": " + (value.get() ? on : off));
        return Button.builder(label.get(), button -> {
                    value.set(!value.get());
                    ClientVisualSettings.SPEC.save();
                    button.setMessage(label.get());
                })
                .bounds(x, y, width, 20)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(help)))
                .build();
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
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        // In the hero menu's colours for your power, like the pages beside it.
        MenuTheme theme = HeroScreen.theme();
        graphics.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, theme.settingsEdge());
        graphics.fill(left, top, left + panelWidth, top + panelHeight, theme.settingsPanel());
        graphics.fill(left, top, left + panelWidth, top + 1, theme.accent());
        graphics.drawCenteredString(font, title, width / 2, top + 12, theme.accent());
        int first = font.split(NOTE, panelWidth - 16).size(), line = 0;
        for (var text : noteLines()) {
            graphics.drawCenteredString(font, text, width / 2, top + notes + line * 10, line < first ? theme.muted() : theme.dim());
            line++;
        }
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
