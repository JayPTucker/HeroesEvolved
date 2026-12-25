package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Something a shader of ours draws in the sky, for a shader pack. Iris skips any shader of ours while it draws the world, so
 * the thing is first drawn into a picture of its own before the frame begins ({@link #paint}), and the picture is laid in
 * the sky with vanilla's shader for an enchantment's glint ({@link #lay}): a picture at its own brightness, with no light,
 * haze or fog on it, and laid the way we say. (The one for glowing eyes is as plain, but Iris always adds it to what is
 * behind, and the pack's own sun shone through.)
 *
 * <p>Used by the struck sun ({@link StruckSun}) and by the moon going over the sun ({@link EclipseSkyRenderer}).
 */
final class SkyPicture {
    /** Where a corner of the drawing lies: {@code x}, {@code y} in the thing's own lengths from its middle, {@code u}, {@code v} in the picture. */
    interface Corner { void at(float x, float y, float u, float v); }

    /** How many frames after it was last laid the picture is still kept up. */
    private static final int KEPT = 60;

    private final int size;
    private final float reach, middle, share;
    private final boolean light;
    private TextureTarget picture;
    private boolean drawn;
    /** Frames since it was last laid, or -1 when there is no picture. */
    private int idle = -1;

    /**
     * {@code reach}: how far out from its middle it goes; {@code middle}: how far its middle part does, which gets
     * {@code share} of the picture. {@code light}: its colours may be brighter than white (kept in half floats).
     */
    SkyPicture(int size, float reach, float middle, float share, boolean light) {
        this.size = size;
        this.reach = reach;
        this.middle = middle;
        this.share = share;
        this.light = light;
    }

    /** Lays it, {@code half} what one of its own lengths is in the sky, its colours {@code r, g, b} times what they are. False if its first picture is still to come. */
    boolean lay(Matrix4f m, float half, float r, float g, float b) {
        idle = 0;
        if (!drawn) return false;
        RenderSystem.setShaderTexture(0, picture.getColorTextureId());
        BufferBuilder out = plain(r, g, b);
        parts((x, y, u, v) -> out.addVertex(m, x * half, FlareSkyRenderer.SKY_DISTANCE, y * half).setUv(u, v));
        finish(out);
        return true;
    }

    private static float glint;

    /** Ready to draw quads of the texture just set, at its own brightness, {@code r, g, b} times over. {@link #finish} draws them. */
    static BufferBuilder plain(float r, float g, float b) {
        RenderSystem.setShader(GameRenderer::getRendertypeGlintShader);
        RenderSystem.resetTextureMatrix();
        RenderSystem.setShaderColor(r, g, b, 1);
        // The player's own "Glint Strength", three quarters as it comes, fades whatever this draws: the pack's sun, twenty
        // times as bright as the sky, blazed through the middle of ours.
        glint = RenderSystem.getShaderGlintAlpha();
        RenderSystem.setShaderGlintAlpha(1);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
    }

    static void finish(BufferBuilder out) {
        BufferUploader.drawWithShader(out.buildOrThrow());
        RenderSystem.setShaderGlintAlpha(glint);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** The drawing in nine parts, the middle one given most of the picture. */
    void parts(Corner out) {
        float rest = (1 - share) / 2;
        float[] at = {-reach, -middle, middle, reach}, in = {0, rest, 1 - rest, 1};
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            out.at(at[i], at[j], in[i], in[j]);
            out.at(at[i + 1], at[j], in[i + 1], in[j]);
            out.at(at[i + 1], at[j + 1], in[i + 1], in[j + 1]);
            out.at(at[i], at[j + 1], in[i], in[j + 1]);
        }
    }

    /** Whether it is being laid under a shader pack, so this frame's picture is wanted. If not, the picture is let go. */
    boolean wanted() {
        if (idle < 0) return false;
        if (idle++ <= KEPT && IrisLink.shadersOn()) return true;
        drop();
        return false;
    }

    private void drop() {
        idle = -1;
        drawn = false;
        if (picture != null) picture.destroyBuffers();
        picture = null;
    }

    /**
     * This frame's picture, before anything of the world is drawn ({@code RenderFrameEvent.Pre}). {@code shader} sets our
     * shader, its numbers and its textures. False if it failed.
     */
    boolean paint(String what, Runnable shader) {
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        try {
            if (picture == null) {
                picture = new TextureTarget(size, size, false, Minecraft.ON_OSX);
                if (light) {
                    GlStateManager._bindTexture(picture.getColorTextureId());
                    GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, size, size, 0, GL11.GL_RGBA, GL11.GL_FLOAT, null);
                }
                picture.setFilterMode(GL11.GL_LINEAR);
            }
            // What the shader leaves out is never written, so last frame's would stay there.
            picture.setClearColor(0, 0, 0, 0);
            picture.clear(Minecraft.ON_OSX);
            picture.bindWrite(true);
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            shader.run();
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            parts((x, y, u, v) -> out.addVertex(u * 2 - 1, v * 2 - 1, 0).setUv(x, y));
            BufferUploader.drawWithShader(out.buildOrThrow());
            drawn = true;
            return true;
        } catch (RuntimeException failure) {
            HeroesEvolved.LOGGER.warn("{} could not be drawn into its picture, and is drawn plainly", what, failure);
            drop();
            return false;
        } finally {
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        }
    }
}
