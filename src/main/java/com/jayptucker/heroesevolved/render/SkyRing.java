package com.jayptucker.heroesevolved.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * The colours of the sky round something in it, taken from the picture a shader pack is making: {@link #POINTS} of them in a
 * ring. A moon in front of the sun can only be hidden in the day sky if it is just the colour of that sky, and every pack
 * makes its own, haze, glare and clouds with it: worked out from vanilla's sky it stood out as a dark lens on the sun.
 * Without a pack it serves over the struck sun, for a moon that hides the flare's wave.
 *
 * <p>Copied on the graphics card from one place to another ({@code glCopyTexSubImage2D}), never read back, so nothing waits for
 * it. The depth there is copied too, so the shader leaves out a point that a hill or a wall is in front of.
 */
final class SkyRing {
    static final int POINTS = 8;
    /**
     * How far out the ring is, in halves of the sun: past its edge and the moon's. Over the struck sun farther, clear of the glare a
     * pack still lays round its own sun behind it. The shader knows both.
     */
    private static final float OUT = 1.3F, OUT_STRUCK = 2.2F;

    private int colours = -1, depths = -1;
    /** The points last copied, one bit each: those on the screen, or, with none of them on it, the last that were. */
    private int taken;

    /** Bits of the points whose colours are known. */
    int taken() { return taken; }

    int colours() { return colours; }
    int depths() { return depths; }

    /** The ring is looked at anew. */
    void forget() { taken = 0; }

    /** Copies the ring round the middle of {@code m}'s sky, {@code half} the sun's half-width, from what a pack has drawn by now. */
    void take(Matrix4f m, float half, boolean struck) {
        float out = half * (struck ? OUT_STRUCK : OUT);
        if (colours < 0) {
            colours = strip(GL30.GL_RGBA16F, GL11.GL_RGBA, GL11.GL_LINEAR);
            depths = strip(GL30.GL_DEPTH_COMPONENT32F, GL11.GL_DEPTH_COMPONENT, GL11.GL_NEAREST);
        }
        Matrix4f clip = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(m);
        var screen = Minecraft.getInstance().getMainRenderTarget();
        // Iris binds the pack's own picture only while a shader of the world is on.
        ShaderInstance shader = GameRenderer.getRendertypeGlintShader();
        RenderSystem.setShader(() -> shader);
        shader.setDefaultUniforms(VertexFormat.Mode.QUADS, RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), Minecraft.getInstance().getWindow());
        shader.apply();
        int before = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        int now = 0;
        for (int i = 0; i < POINTS; i++) {
            float a = Mth.TWO_PI * i / POINTS;
            Vector4f at = clip.transform(new Vector4f(Mth.cos(a) * out, FlareSkyRenderer.SKY_DISTANCE, Mth.sin(a) * out, 1));
            if (at.w <= 0 || Math.abs(at.x) >= at.w || Math.abs(at.y) >= at.w) continue;
            int x = Mth.clamp((int) ((at.x / at.w * .5F + .5F) * screen.width), 0, screen.width - 1), y = Mth.clamp((int) ((at.y / at.w * .5F + .5F) * screen.height), 0, screen.height - 1);
            GlStateManager._bindTexture(colours);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, i, 0, x, y, 1, 1);
            GlStateManager._bindTexture(depths);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, i, 0, x, y, 1, 1);
            now |= 1 << i;
        }
        // (Kept from a wider look, a point off the screen's edge left the moon in broad daylight through all of totality.)
        if (now != 0) taken = now;
        GlStateManager._bindTexture(before);
        shader.clear();
    }

    private static int strip(int kept, int format, int filter) {
        int id = TextureUtil.generateTextureId();
        GlStateManager._bindTexture(id);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
        GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, kept, POINTS, 1, 0, format, GL11.GL_FLOAT, null);
        return id;
    }
}
