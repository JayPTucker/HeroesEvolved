package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.formula.CentrifugeMenu;
import com.jayptucker.heroesevolved.formula.SynthesisStationBlockEntity;
import com.jayptucker.heroesevolved.formula.SynthesisStationMenu;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/**
 * The lab machines' screens, drawn from our own sheets ({@code tools/generate-lab-screens.py}): a steel frame, a dark
 * instrument face with an outline in each empty slot of what goes there, and the machine's moving parts laid over it.
 * They once reused the furnace and brewing stand, whose blaze-powder outline sat round the slot that takes glowstone
 * (Discord, December 2026). Where each moving part sits, on the screen and in the sheet, is the generator's numbers.
 * Both run on RF and a Corona Cell ({@link MachinePower}): an RF gauge fills up the face's left edge (its tooltip gives
 * the numbers), and while a machine waits for something its reason shows beside the title.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LabScreens {
    private LabScreens() {}

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(ModMenus.CENTRIFUGE.get(), CentrifugeScreen::new);
        event.register(ModMenus.SYNTHESIS_STATION.get(), SynthesisStationScreen::new);
    }

    private static ResourceLocation sheet(String name) {
        return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/container/" + name + ".png");
    }

    private abstract static class LabScreen<T extends net.minecraft.world.inventory.AbstractContainerMenu> extends AbstractContainerScreen<T> {
        LabScreen(T menu, Inventory inventory, Component title) { super(menu, inventory, title); }

        /** Game time with the frame's share of a tick, for what turns and rises. */
        float time(float partialTick) {
            return minecraft == null || minecraft.level == null ? 0 : (minecraft.level.getGameTime() % 24_000) + partialTick;
        }

        /** The RF gauge, on the face's left edge (tools/generate-lab-screens.py: RF, RF_SHEET, RF_SIZE). */
        static final int RF_X = 10, RF_Y = 19, RF_U = 240, RF_V = 80, RF_W = 5, RF_H = 48;

        abstract int energy();

        abstract String waiting();

        abstract MachinePower.Spec spec();

        abstract ResourceLocation texture();

        void drawEnergy(GuiGraphics graphics) {
            int height = Mth.clamp(Mth.ceil(RF_H * energy() / 1000F), 0, RF_H);
            if (height > 0) graphics.blit(texture(), leftPos + RF_X, topPos + RF_Y + RF_H - height, RF_U, RF_V + RF_H - height, RF_W, height);
        }

        @Override
        protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
            super.renderLabels(graphics, mouseX, mouseY);
            String waiting = waiting();
            if (waiting != null) {
                Component why = Component.translatable("gui.heroesevolved.machine." + waiting);
                graphics.drawString(font, why, imageWidth - 8 - font.width(why), titleLabelY, 0xB04A3A, false);
            }
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            renderTooltip(graphics, mouseX, mouseY);
            if (mouseX >= leftPos + RF_X - 1 && mouseX < leftPos + RF_X + RF_W + 1
                    && mouseY >= topPos + RF_Y - 1 && mouseY < topPos + RF_Y + RF_H + 1) {
                int capacity = spec().capacity();
                graphics.renderComponentTooltip(font, java.util.List.of(
                        Component.translatable("gui.heroesevolved.machine.energy", energy() * capacity / 1000, capacity),
                        Component.translatable("gui.heroesevolved.machine.energy_use", spec().perTick(), spec().corona())
                                .withStyle(net.minecraft.ChatFormatting.GRAY)), mouseX, mouseY);
            }
        }
    }

    /**
     * The Centrifuge: the blood sample and the Corona Cell that pays for its spin on the left, the rotor in the middle (it turns
     * while it spins), the catalyst out on the right through a pipe that fills as the spin goes on.
     */
    public static final class CentrifugeScreen extends LabScreen<CentrifugeMenu> {
        private static final ResourceLocation TEXTURE = sheet("centrifuge");
        /** The rotor: eight frames of a quarter turn, six to a row from the sheet's (0, 166). */
        public static final int ROTOR_X = 68, ROTOR_Y = 22, ROTOR_SIZE = 41, ROTOR_FRAMES = 8, ROTOR_V = 166;
        static final int LAMP_X = 45, LAMP_Y = 51, LAMP_U = 176, LAMP_V = 0, LAMP_SIZE = 11;
        static final int WIRE_X = 44, WIRE_Y = 56, WIRE_U = 176, WIRE_V = 12, WIRE_W = 30, WIRE_H = 2;
        public static final int PIPE_X = 110, PIPE_Y = 41, PIPE_U = 176, PIPE_V = 16, PIPE_W = 18, PIPE_H = 3;
        /** Rotor frames a tick while it spins: three, a little under two turns a second. */
        static final float SPIN = 3;

        public CentrifugeScreen(CentrifugeMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

        @Override int energy() { return menu.energy(); }
        @Override String waiting() { return menu.waiting(); }
        @Override MachinePower.Spec spec() { return MachinePower.CENTRIFUGE; }
        @Override ResourceLocation texture() { return TEXTURE; }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            int left = leftPos, top = topPos;
            RenderSystem.enableBlend();
            graphics.blit(TEXTURE, left, top, 0, 0, imageWidth, imageHeight);
            drawEnergy(graphics);
            if (menu.charged()) {
                graphics.blit(TEXTURE, left + LAMP_X, top + LAMP_Y, LAMP_U, LAMP_V, LAMP_SIZE, LAMP_SIZE);
                graphics.blit(TEXTURE, left + WIRE_X, top + WIRE_Y, WIRE_U, WIRE_V, WIRE_W, WIRE_H);
            }
            boolean spinning = menu.charged() && menu.progress() > 0 && menu.waiting() == null;
            int frame = spinning ? Mth.floor(time(partialTick) * SPIN) % ROTOR_FRAMES : 0;
            graphics.blit(TEXTURE, left + ROTOR_X, top + ROTOR_Y, (frame % 6) * ROTOR_SIZE, ROTOR_V + frame / 6 * ROTOR_SIZE,
                    ROTOR_SIZE, ROTOR_SIZE);
            int width = Mth.ceil((float) PIPE_W * menu.progress() / menu.total());
            if (width > 0) graphics.blit(TEXTURE, left + PIPE_X, top + PIPE_Y, PIPE_U, PIPE_V, Math.min(width, PIPE_W), PIPE_H);
            RenderSystem.disableBlend();
        }
    }

    /**
     * The Synthesis Station: the Corona Cell on the left with a gauge of what it has left, the reagent on top over a
     * funnel, three vials on a manifold below, and the reaction column on the right, which fills (and bubbles) as a
     * brew goes on while the pipes glow with what runs through them.
     */
    public static final class SynthesisStationScreen extends LabScreen<SynthesisStationMenu> {
        private static final ResourceLocation TEXTURE = sheet("synthesis_station");
        static final int GAUGE_X = 19, GAUGE_Y = 45, GAUGE_U = 176, GAUGE_V = 0, GAUGE_W = 18, GAUGE_H = 5;
        public static final int COLUMN_X = 138, COLUMN_Y = 20, COLUMN_U = 176, COLUMN_V = 8, COLUMN_W = 10, COLUMN_H = 46;
        static final int BUBBLE_U = 188, BUBBLE_V = 8;
        static final int LIT_X = 62, LIT_Y = 36, LIT_U = 176, LIT_V = 56, LIT_W = 76, LIT_H = 13;

        public SynthesisStationScreen(SynthesisStationMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

        @Override int energy() { return menu.energy(); }
        @Override String waiting() { return menu.waiting(); }
        @Override MachinePower.Spec spec() { return MachinePower.SYNTHESIS; }
        @Override ResourceLocation texture() { return TEXTURE; }

        @Override
        protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
            int left = leftPos, top = topPos;
            RenderSystem.enableBlend();
            graphics.blit(TEXTURE, left, top, 0, 0, imageWidth, imageHeight);
            drawEnergy(graphics);
            int fuel = Mth.clamp(Mth.ceil(GAUGE_W * menu.cell() / (float) CoronaCellItem.MAX), 0, GAUGE_W);
            if (fuel > 0) graphics.blit(TEXTURE, left + GAUGE_X, top + GAUGE_Y, GAUGE_U, GAUGE_V, fuel, GAUGE_H);
            int brew = menu.brewTime();
            if (brew > 0) {
                graphics.blit(TEXTURE, left + LIT_X, top + LIT_Y, LIT_U, LIT_V, LIT_W, LIT_H);
                float done = 1 - brew / (float) SynthesisStationBlockEntity.BREW_TICKS;
                int height = Mth.clamp(Mth.ceil(COLUMN_H * done), 1, COLUMN_H);
                int floor = top + COLUMN_Y + COLUMN_H;
                graphics.blit(TEXTURE, left + COLUMN_X, floor - height, COLUMN_U, COLUMN_V + COLUMN_H - height, COLUMN_W, height);
                // Bubbles rise through what has filled so far, each on its own lane and pace.
                float time = time(partialTick);
                for (int i = 0; i < 5; i++) {
                    if (height < 6) break;
                    float rise = (time * (0.5F + 0.13F * i) + i * 17) % (height - 3);
                    int size = i % 2 == 0 ? 3 : 2;
                    int x = left + COLUMN_X + 1 + (i * 3) % (COLUMN_W - size - 1);
                    graphics.blit(TEXTURE, x, floor - size - 1 - (int) rise, BUBBLE_U + (size == 3 ? 0 : 4), BUBBLE_V, size, size);
                }
            }
            RenderSystem.disableBlend();
        }
    }
}
