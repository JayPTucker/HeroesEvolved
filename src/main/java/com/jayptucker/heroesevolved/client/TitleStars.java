package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;

/** The space behind the title: nearly black, with small square stars that come out as the daylight goes. */
final class TitleStars {
    private static final int COUNT = 420;
    private static final int WARM = 0xFFE2C4, COLD = 0xC9DCFF, WHITE = 0xF1F5FF;

    private TitleStars() {}

    static void draw(GuiGraphics graphics, TitleScene scene) {
        int width = scene.width(), height = scene.height(), horizon = Math.round(height * 0.6F);
        graphics.fillGradient(0, 0, width, horizon, 0xFF01030A, 0xFF030A16);
        graphics.fillGradient(0, horizon, width, height, 0xFF030A16, 0xFF02060D);
        graphics.flush();
        float there = TitleScene.ease(scene.age(), 0.1F, 0.9F) * (0.45F + 0.55F * (1 - scene.day()));
        if (there <= 0) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var matrix = graphics.pose().last().pose();
        float pixel = (float) (1 / net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale());
        // They go by as the camera flies off from where the title has it.
        float aside = TitleCamera.turned() * height, up = TitleCamera.tilted() * height;
        BufferBuilder stars = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < COUNT; i++) {
            float depth = Canvas.hash(3, i), large = (float) Math.pow(Canvas.hash(4, i), 6), kind = Canvas.hash(7, i);
            // The camera rises over the world, and the nearer ones go by a little faster.
            float x = Mth.positiveModulo(Canvas.hash(1, i) * 1.1F * width - aside, 1.1F * width) - 0.05F * width;
            float y = Mth.positiveModulo(Canvas.hash(2, i) * 1.25F * height - up, 1.25F * height) - 0.02F * height - (1 - scene.settled()) * scene.motion() * height * (0.10F + 0.10F * depth);
            float half = Math.max(pixel, height * (0.0011F + 0.0022F * large)) / 2;
            float twinkle = 0.75F + 0.25F * Mth.sin(scene.age() * scene.motion() * (0.6F + 1.7F * Canvas.hash(5, i)) + Canvas.hash(6, i) * Mth.TWO_PI);
            int color = kind < 0.2F ? WARM : kind < 0.5F ? COLD : WHITE;
            int alpha = Math.round(255 * Mth.clamp(there * twinkle * (0.22F + 0.35F * depth + 0.43F * large), 0, 1));
            int argb = alpha << 24 | color;
            stars.addVertex(matrix, x - half, y - half, 0).setColor(argb);
            stars.addVertex(matrix, x - half, y + half, 0).setColor(argb);
            stars.addVertex(matrix, x + half, y + half, 0).setColor(argb);
            stars.addVertex(matrix, x + half, y - half, 0).setColor(argb);
        }
        BufferUploader.drawWithShader(stars.buildOrThrow());
    }
}
