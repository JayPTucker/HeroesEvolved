package com.jayptucker.heroesevolved.client.landfalls;

import com.jayptucker.heroesevolved.landfalls.Chart;
import com.jayptucker.heroesevolved.landfalls.ChartBlockEntity;
import com.jayptucker.heroesevolved.landfalls.ChartLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Navigator's wall close up: the whole of it fills the screen, the wheel brings a part of it nearer and dragging moves along it.
 * The game goes on behind it.
 */
public final class ChartScreen extends Screen {
    private static final double NEAREST = 4;
    private final ChartBlockEntity board;
    private double near = 1, midX = ChartLayout.W / 2.0, midY = ChartLayout.H / 2.0;

    private ChartScreen(ChartBlockEntity board) {
        super(Component.translatable("block.heroesevolved.landing_chart"));
        this.board = board;
    }
    public static void open(ChartBlockEntity board) { Minecraft.getInstance().setScreen(new ChartScreen(board)); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        var player = Minecraft.getInstance().player;
        if (board.isRemoved() || player == null || player.distanceToSqr(board.getBlockPos().getCenter()) > 12 * 12) onClose();
    }

    /** Screen units to one of the sheet's pixels. */
    private double scale() { return Math.min((width - 16.0) / ChartLayout.W, (height - 30.0) / ChartLayout.H) * near; }
    private void hold() {
        double halfW = Math.min(ChartLayout.W / 2.0, width / 2.0 / scale()), halfH = Math.min(ChartLayout.H / 2.0, height / 2.0 / scale());
        midX = Mth.clamp(midX, halfW, ChartLayout.W - halfW);
        midY = Mth.clamp(midY, halfH, ChartLayout.H - halfH);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) { graphics.fill(0, 0, width, height, 0xC4080605); }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        hold();
        Chart chart = board.chart();
        ResourceLocation picture = ChartPictures.of(chart);
        double s = scale();
        if (picture != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(width / 2.0 - midX * s, (height - 14) / 2.0 - midY * s, 0);
            graphics.pose().scale((float) s, (float) s, 1);
            graphics.fill(-14, -14, ChartLayout.W + 14, ChartLayout.H + 14, 0xFF2A1B10);
            graphics.fill(-5, -5, ChartLayout.W + 5, ChartLayout.H + 5, 0xFF150D07);
            graphics.blit(picture, 0, 0, 0, 0, ChartLayout.W, ChartLayout.H, ChartLayout.W, ChartLayout.H);
            graphics.pose().popPose();
        }
        graphics.drawCenteredString(font, Component.translatable("landfalls.heroesevolved.look"), width / 2, height - 11, 0xFFB8AA92);
    }

    @Override public boolean mouseScrolled(double x, double y, double across, double up) {
        // Toward what the pointer is on.
        double s = scale(), sheetX = midX + (x - width / 2.0) / s, sheetY = midY + (y - (height - 14) / 2.0) / s;
        near = Mth.clamp(near * Math.pow(1.2, up), 1, NEAREST);
        midX = sheetX - (x - width / 2.0) / scale();
        midY = sheetY - (y - (height - 14) / 2.0) / scale();
        hold();
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        midX -= dx / scale();
        midY -= dy / scale();
        hold();
        return true;
    }
}
