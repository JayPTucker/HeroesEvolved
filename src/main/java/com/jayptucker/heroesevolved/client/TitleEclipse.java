package com.jayptucker.heroesevolved.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The title's square sun, the moon that covers it, and the O that they end as. */
public final class TitleEclipse {
    /** Half the covered sun's square, in the pictures' own lengths. */
    static final int HALF = 36;
    /** The square in the sun's own picture is smaller, to leave room for its glow. */
    private static final float SUN_HALF = 13;
    private static final int MOON = 0xFF010309;
    private static final ResourceLocation HALO = TitleMenu.texture("eclipse_halo");
    private static final ResourceLocation CORONA = TitleMenu.texture("corona");
    private static final ResourceLocation SUN = TitleMenu.texture("eclipse_sun");
    private static final ResourceLocation FIRST_LIGHT = TitleMenu.texture("first_light");

    private TitleEclipse() {}

    /** Whether it is clear of the land by now, and stands in front: the aurora's light would grey its black. */
    static boolean risen(TitleScene scene) {
        return scene.age() > 2.6F;
    }

    static void draw(GuiGraphics graphics, TitleScene scene) {
        float age = scene.age(), crown = scene.crown(), left = 1 - scene.covered();
        float opening = TitleScene.ease(age, 0.02F, 0.16F);
        float size = scene.view().sunSize() * scene.height() / HALF;
        if (opening <= 0 || scene.scale() <= 0) return;

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(scene.width() / 2.0F + scene.view().sunX() * scene.height(), scene.view().sunY() * scene.height(), 0);
        pose.scale(size, size, 1);
        float time = age * scene.motion();
        // The last of the sun, at the corner the moon reaches last.
        float flash = TitleScene.ease(age, 2.9F, TitleScene.TOTALITY) * (1 - TitleScene.ease(age, 3.35F, 4.3F));
        if (crown < 1) {
            // What is left of it stays as bright until the moon has all of it.
            glow(graphics, SUN, 0, 0, (HALF - 1) / SUN_HALF, opening * (1 - TitleScene.ease(age, TitleScene.TOTALITY - 0.15F, 3.5F)));
            light(() -> glow(graphics, FIRST_LIGHT, 0, 0, 3.6F, opening * left * 0.9F));
        }
        // All of the light is behind the moon but the glare: over it, it would show on its black.
        if (crown > 0) logoHalo(graphics, time, crown);
        if (flash > 0) light(() -> glow(graphics, FIRST_LIGHT, 30, -34, 2.2F + 2 * flash, flash));
        if (left < 1) moon(graphics, left);
        if (crown > 0) {
            glow(graphics, CORONA, 0, 0, 1, crown);
            logoGlare(graphics, time, crown);
        }
        if (flash > 0) light(() -> glow(graphics, FIRST_LIGHT, 30, -34, 1.2F + 0.8F * flash, flash));
        pose.popPose();
    }

    /** The O it ends as, alone, for another word ({@code client/newworld/LoadingWord}): its square {@code size} wide about {@code x, y}. */
    public static void letter(GuiGraphics graphics, float x, float y, float size, float time, float strength) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(size / (2 * HALF), size / (2 * HALF), 1);
        logoHalo(graphics, time, strength);
        glow(graphics, CORONA, 0, 0, 1, strength);
        logoGlare(graphics, time, strength);
        pose.popPose();
    }

    /** It can't be seen until it is over the sun, so a bite goes missing from the lower left and grows. */
    private static void moon(GuiGraphics graphics, float left) {
        float off = left * 78, wide = 2 * HALF - off, high = 2 * HALF - off * 0.92F;
        if (wide <= 0) return;
        TitleMenu.tint(graphics, 1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var matrix = graphics.pose().last().pose();
        BufferBuilder bite = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bite.addVertex(matrix, -HALF, HALF - high, 0).setColor(MOON);
        bite.addVertex(matrix, -HALF, HALF, 0).setColor(MOON);
        bite.addVertex(matrix, wide - HALF, HALF, 0).setColor(MOON);
        bite.addVertex(matrix, wide - HALF, HALF - high, 0).setColor(MOON);
        BufferUploader.drawWithShader(bite.buildOrThrow());
    }

    private static void logoHalo(GuiGraphics graphics, float time, float strength) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotation(0.16F * Mth.sin(time * 0.34F)));
        light(() -> glow(graphics, HALO, 0, 0, 1.35F, (0.59F + 0.14F * Mth.cos(time * 0.45F)) * strength));
        pose.popPose();
    }

    private static void logoGlare(GuiGraphics graphics, float time, float strength) {
        float x = 29 + 2.8F * Mth.sin(time * 0.52F);
        float y = -34;
        float pulse = 0.80F + 0.17F * Mth.cos(time * 0.89F) + 0.03F * Mth.sin(time * 1.41F);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(2.45F + 0.28F * Mth.sin(time * 0.58F), 1.65F, 1);
        light(() -> glow(graphics, FIRST_LIGHT, 0, 0, 1, (0.22F + 0.36F * pulse) * strength));
        pose.popPose();
        glow(graphics, FIRST_LIGHT, x, y, 1, pulse * strength);
    }

    /** Adds what it draws to what is behind. */
    private static void light(Runnable drawing) {
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        drawing.run();
        RenderSystem.defaultBlendFunc();
    }

    private static void glow(GuiGraphics graphics, ResourceLocation texture, float x, float y, float scale, float alpha) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1);
        TitleMenu.tint(graphics, alpha);
        graphics.blit(texture, -112, -112, 224, 224, 0, 0, 512, 512, 512, 512);
        pose.popPose();
    }
}
