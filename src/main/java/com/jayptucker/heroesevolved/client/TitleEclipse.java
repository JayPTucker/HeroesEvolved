package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.client.effects.setpiece.Canvas;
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
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The title's square sun, the moon that covers it, and the O that they end as. */
public final class TitleEclipse {
    /** Half the covered sun's square, in the pictures' own lengths. */
    static final int HALF = 36;
    /** The square in the sun's own picture is smaller, to leave room for its glow. */
    private static final float SUN_HALF = 13;
    private static final int MOON = 0xFF010309, RIM_LIGHT = 0xE9E2C4;
    /** How many squares a side of the moon has each way. */
    private static final int CELLS = 8;
    /** How far the sun comes out at the most, in halves of its width. */
    private static final float SLIP = 1.15F;
    private static final TitleCamera.Swing STILL = new TitleCamera.Swing(0, 0, 0, 0);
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
        TitleCamera.Swing swing = TitleCamera.swing();
        float out = left > 0 ? 0 : swing.out(), turned = left > 0 ? 0 : TitleScene.ease(Math.abs(swing.turn()) + Math.abs(swing.lean()), 0, 0.30F);
        if (crown < 1) {
            // What is left of it stays as bright until the moon has all of it.
            glow(graphics, SUN, 0, 0, (HALF - 1) / SUN_HALF, opening * (1 - TitleScene.ease(age, TitleScene.TOTALITY - 0.15F, 3.5F)));
            light(() -> glow(graphics, FIRST_LIGHT, 0, 0, 3.6F, opening * left * 0.9F));
        }
        // All of the light is behind the moon but the glare: over it, it would show on its black.
        if (crown > 0) logoHalo(graphics, time, crown);
        if (flash > 0) light(() -> glow(graphics, FIRST_LIGHT, 30, -34, 2.2F + 2 * flash, flash));
        if (out > 0) sun(graphics, swing, out);
        if (left < 1) moon(graphics, left);
        if (crown > 0) {
            glow(graphics, CORONA, 0, 0, 1, crown * (1 - turned));
            if (turned > 0) block(graphics, swing, turned);
            logoGlare(graphics, time, crown, swing, out);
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
        logoGlare(graphics, time, strength, STILL, 0);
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

    /** What of the sun is out from behind the moon while the camera flies. */
    private static void sun(GuiGraphics graphics, TitleCamera.Swing swing, float out) {
        float x = swing.x() * HALF * SLIP, y = swing.y() * HALF * SLIP, bright = TitleScene.ease(out, 0, 0.30F);
        light(() -> glow(graphics, FIRST_LIGHT, x, y, 3.0F, 0.75F * bright * out));
        glow(graphics, SUN, x, y, (HALF - 1) / SUN_HALF, bright);
    }

    /**
     * The moon as the block it is, turned: its sides of moon stone, lit from behind where the sun is out, and black where they face us. So
     * far off a block has no perspective, and each of its faces is a plain slanted square.
     */
    private static void block(GuiGraphics graphics, TitleCamera.Swing swing, float turned) {
        Quaternionf turn = new Quaternionf().rotateX(swing.lean()).rotateY(swing.turn());
        float out = swing.out();
        Vector3f sun = new Vector3f(swing.x(), swing.y(), -0.55F * Math.max(out, 0.01F)).normalize();
        TitleMenu.tint(graphics, 1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        var matrix = graphics.pose().last().pose();
        BufferBuilder quads = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        // The light at its edge: the same block a little larger, behind it, and out to the side that the sun is on.
        float bright = TitleScene.ease(out, 0, 0.30F) / Math.max(out, 0.01F);
        Matrix4f behind = new Matrix4f(matrix).translate(swing.x() * bright, swing.y() * bright, 0);
        for (int side = 0; side < 6; side++) face(quads, behind, turn, side, 1, HALF + 0.7F, (row, column, normal, depth) -> RIM_LIGHT | Math.round(215 * turned) << 24);
        for (int side = 0; side < 6; side++) {
            int which = side;
            face(quads, matrix, turn, side, CELLS, HALF, (row, column, normal, depth) -> {
                float stone = 0.62F + 0.38F * Canvas.hash(11 + which, row * CELLS + column);
                float lit = Math.max(normal.dot(sun) + 0.22F, 0) * TitleScene.ease(out, 0.02F, 0.45F) * (0.35F + 0.65F * Mth.clamp(0.5F - depth / (2 * HALF), 0, 1)) * stone;
                float dim = turned * stone;
                return 0xFF000000 | part(0.008F + 0.98F * lit + 0.018F * dim) << 16 | part(0.022F + 0.74F * lit + 0.055F * dim) << 8 | part(0.042F + 0.46F * lit + 0.060F * dim);
            });
        }
        BufferUploader.drawWithShader(quads.buildOrThrow());
        RenderSystem.enableCull();
    }

    private interface Stone {
        int color(int row, int column, Vector3f normal, float depth);
    }

    /** One side of a turned block, if it is to be seen at all, in {@code cells} by {@code cells} squares. */
    private static void face(BufferBuilder quads, Matrix4f matrix, Quaternionf turn, int side, int cells, float half, Stone stone) {
        float to = (side & 1) == 0 ? 1 : -1;
        Vector3f normal = new Vector3f(side < 2 ? to : 0, side >> 1 == 1 ? to : 0, side > 3 ? to : 0);
        Vector3f across = new Vector3f(normal.y, normal.z, normal.x), down = new Vector3f(normal.z, normal.x, normal.y);
        turn.transform(normal);
        turn.transform(across);
        turn.transform(down);
        if (normal.z <= 0.001F) return;
        float step = 2 * half / cells;
        Vector3f p = new Vector3f();
        for (int row = 0; row < cells; row++) for (int column = 0; column < cells; column++) {
            float a = -half + column * step, d = -half + row * step;
            float depth = normal.z * half + across.z * (a + step / 2) + down.z * (d + step / 2);
            int color = stone.color(row, column, normal, depth);
            for (int corner = 0; corner < 4; corner++) {
                float u = a + (corner == 1 || corner == 2 ? step : 0), v = d + (corner > 1 ? step : 0);
                p.set(normal).mul(half).fma(u, across).fma(v, down);
                quads.addVertex(matrix, p.x, p.y, 0).setColor(color);
            }
        }
    }

    private static int part(float light) {
        return Math.round(255 * Mth.clamp(light, 0, 1));
    }

    /** The glare stands at the corner the sun was last seen at, and goes round to wherever the sun is out. */
    private static void logoGlare(GuiGraphics graphics, float time, float strength, TitleCamera.Swing swing, float out) {
        float gone = TitleScene.ease(out, 0, 0.40F), edge = gone == 0 ? 0 : HALF * (1 + 0.5F * SLIP * out) / Math.max(Math.abs(swing.x()), Math.abs(swing.y()));
        float x = Mth.lerp(gone, 29 + 2.8F * Mth.sin(time * 0.52F), swing.x() * edge);
        float y = Mth.lerp(gone, -34, swing.y() * edge);
        // (Round the edge, not across the black.)
        float round = Math.max(1, Mth.lerp(gone, 34, HALF) / Math.max(1, Math.max(Math.abs(x), Math.abs(y))));
        x *= round;
        y *= round;
        float large = 1 + 1.1F * gone;
        // As the moon shuts on the last of the sun again, that flares up.
        float last = 1.2F * out / 0.10F * (float) Math.exp(1 - out / 0.10F);
        float pulse = 0.80F + 0.17F * Mth.cos(time * 0.89F) + 0.03F * Mth.sin(time * 1.41F) + last;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale((2.45F + 0.28F * Mth.sin(time * 0.58F)) * large, 1.65F * large, 1);
        light(() -> glow(graphics, FIRST_LIGHT, 0, 0, 1, (0.22F + 0.36F * pulse) * strength));
        pose.popPose();
        glow(graphics, FIRST_LIGHT, x, y, large, pulse * strength);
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
