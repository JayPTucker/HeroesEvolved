package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * A copy of the frame's depth as a texture, for effects that must know what lies behind them: light that fades where it
 * meets a wall, and marks and light laid over real ground ({@code setpiece/Radiance}). A copy, because reading the depth
 * that is being tested against is undefined. The sibling of {@link SceneCopy}, and off when that is.
 */
public final class SceneDepth {
    private static TextureTarget copy;
    private static boolean broken;

    private SceneDepth() {}

    /** Copies the main target's depth as it stands; the copy's texture id, or -1. Whatever was bound for drawing stays bound. */
    public static int take() {
        if (broken || !SceneCopy.available()) return -1;
        RenderSystem.assertOnRenderThread();
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            if (copy == null) copy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            // Depth only copies between buffers laid out alike, and another mod may have added a stencil to the frame's.
            if (main.isStencilEnabled() && !copy.isStencilEnabled()) copy.enableStencil();
            if (copy.width != main.width || copy.height != main.height) copy.resize(main.width, main.height, Minecraft.ON_OSX);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, copy.width, copy.height, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            return copy.getDepthTextureId();
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Could not copy the frame's depth; light no longer falls on the ground", failure);
            return -1;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
        }
    }
}
