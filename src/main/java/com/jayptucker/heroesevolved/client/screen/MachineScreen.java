package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.formula.MachineMenu;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every machine's screen (December 2026): one console, so a player who has learned one has learned them all. Its name is in the
 * plate at the top; under it is the machine's own window; the strip below says what it is doing or, first of all, the one thing it
 * still needs, with a lamp beside it (amber: waiting for you; teal: at work); beside the inventory is the power bay, where the RF
 * gauge, the Corona gauge and the Corona Cell's slot always are. The picture is a 512 x 512 sheet from
 * {@code tools/generate-machine-screens.py}, which has the same numbers as here and in {@link MachineMenu}.
 */
public abstract class MachineScreen<T extends MachineMenu> extends AbstractContainerScreen<T> {
    private static final int RF_X = 185, CORONA_X = 200, GAUGE_Y = 14, GAUGE_W = 9, GAUGE_H = 56, RF_U = 256, CORONA_U = 268, LAMP_U = 280;
    /** On the dark displays: plain words, what is wanted, and what is going well. */
    protected static final int TEXT = 0xC4EFE8, DIM = 0x7FA0A6, WANTS = 0xFFC45C, WORKS = 0x8CF5E4;

    private final ResourceLocation sheet;

    protected MachineScreen(T menu, Inventory inventory, Component title, String sheet) {
        super(menu, inventory, title);
        this.sheet = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/container/" + sheet + ".png");
        imageWidth = MachineMenu.WIDTH;
        imageHeight = menu.height();
    }

    /** What the strip says, and how its lamp is lit. */
    protected record Says(Component line, Lamp lamp) {
        static Says idle(Component line) { return new Says(line, Lamp.IDLE); }
        static Says wants(Component line) { return new Says(line, Lamp.WAITING); }
        static Says works(Component line) { return new Says(line, Lamp.WORKING); }
    }
    protected enum Lamp { IDLE, WAITING, WORKING }

    protected abstract Says says();
    protected abstract MachinePower.Spec spec();
    /** The machine's own window: what moves in it, under the items. */
    protected abstract void window(GuiGraphics g, float partial, int mouseX, int mouseY);
    /** What it burns, for the RF gauge's tooltip. */
    protected abstract Component burns();
    /** The words in its window. */
    protected void words(GuiGraphics g) {}
    /** A tooltip for whatever of its own the mouse is on: true if it drew one. */
    protected boolean tells(GuiGraphics g, int mouseX, int mouseY) { return false; }

    protected static Component need(String what, Object... args) { return Component.translatable("gui.heroesevolved.machine." + what, args); }
    protected static String n(long value) { return NumberFormat.getIntegerInstance(Locale.ROOT).format(value); }

    /** Lays a part of the sheet over the screen, at the screen's own places. */
    protected final void part(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        if (w > 0 && h > 0) g.blit(sheet, leftPos + x, topPos + y, u, v, w, h, 512, 512);
    }

    /** Game time with the frame's share of a tick, for what turns and rises. (A day of it: a float loses a month-old world's ticks.) */
    protected final float time(float partial) {
        return minecraft == null || minecraft.level == null ? 0 : minecraft.level.getGameTime() % 24_000 + partial;
    }

    protected final boolean over(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + w && mouseY >= topPos + y && mouseY < topPos + y + h;
    }

    /** Presses one of the menu's buttons on the server. */
    protected final void press(int button, SoundEvent sound, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    protected final void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        RenderSystem.enableBlend();
        part(g, 0, 0, 0, 0, imageWidth, imageHeight);
        window(g, partial, mouseX, mouseY);
        RenderSystem.enableBlend();
        int top = menu.inventory() + GAUGE_Y;
        int rf = lit(menu.energy() / 1000F), corona = lit(menu.cell() / (float) CoronaCellItem.MAX);
        part(g, RF_X, top + GAUGE_H - rf, RF_U, GAUGE_H - rf, GAUGE_W, rf);
        part(g, CORONA_X, top + GAUGE_H - corona, CORONA_U, GAUGE_H - corona, GAUGE_W, corona);
        Lamp lamp = says().lamp;
        // The one that waits blinks, slowly.
        boolean dark = lamp == Lamp.WAITING && time(partial) % 20 >= 14;
        part(g, 11, menu.strip() + 4, LAMP_U + (dark ? 0 : lamp.ordinal()) * 8, 0, 7, 7);
        RenderSystem.disableBlend();
    }

    /** How much of a gauge is lit: whole bars, three pixels each, and one bar for anything at all. */
    private static int lit(float share) {
        if (share <= 0) return 0;
        return Mth.clamp(Mth.ceil(share * GAUGE_H / 3F) * 3, 2, GAUGE_H);
    }

    @Override
    protected final void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        fitted(g, title, 13, 6, 134, TEXT);
        words(g);
        Says says = says();
        fitted(g, says.line, 23, menu.strip() + 3, 212, says.lamp == Lamp.WAITING ? WANTS : says.lamp == Lamp.WORKING ? WORKS : DIM);
    }

    /** One line, drawn smaller if it is wider than its place (another language's words are often longer). */
    protected final void fitted(GuiGraphics g, Component line, int x, int y, int width, int color) {
        int wide = font.width(line);
        if (wide <= width) { g.drawString(font, line, x, y, color, false); return; }
        float k = width / (float) wide;
        g.pose().pushPose();
        g.pose().translate(x, y + (8 - 8 * k) / 2, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, line, 0, 0, color, false);
        g.pose().popPose();
    }

    @Override
    public final void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int bay = menu.inventory() + GAUGE_Y;
        MachinePower.Spec spec = spec();
        if (over(mouseX, mouseY, RF_X - 2, bay - 13, GAUGE_W + 4, GAUGE_H + 15)) {
            int capacity = capacity();
            g.renderComponentTooltip(font, List.of(need("energy", n((long) menu.energy() * capacity / 1000), n(capacity)),
                    burns().copy().withStyle(ChatFormatting.GRAY), need("energy_from").copy().withStyle(ChatFormatting.DARK_GRAY)), mouseX, mouseY);
        } else if (over(mouseX, mouseY, CORONA_X - 2, bay - 13, GAUGE_W + 4, GAUGE_H + 15)) {
            List<Component> lines = new ArrayList<>(List.of(need("corona", menu.cell(), CoronaCellItem.MAX)));
            if (spec.corona() > 0 && spec.coronaTicks() == 0) lines.add(need("corona_jobs", menu.cell() / spec.corona(), spec.corona()).copy().withStyle(ChatFormatting.GRAY));
            lines.add(need("corona_from").copy().withStyle(ChatFormatting.DARK_GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (!tells(g, mouseX, mouseY)) {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    /** What its battery holds (a Range Upgrade's bigger one is the machine's to say). */
    protected int capacity() { return spec().capacity(); }
}
