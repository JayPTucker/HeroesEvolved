package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * A copy of the frame drawn so far, as a texture something can sample while drawing over the same frame: the
 * refraction of a sonic's cry ({@code setpiece/Refraction}) and a dazed player's double vision ({@code SonicDazeClient}).
 * One texture the size of the main target, re-copied on each {@link #take}. Under an Iris shader pack, or after a
 * failure, there is nothing to copy ({@link #available} is false) and those effects switch off.
 */
public final class SceneCopy {
    private static TextureTarget copy;
    private static boolean broken;

    private SceneCopy() {}

    public static boolean available() { return !broken && !IrisLink.shadersOn(); }

    /**
     * Copies the main target's colour as it stands and returns the copy's texture id, or -1 if it can't. Whatever
     * framebuffer was bound for drawing is bound again afterwards.
     */
    public static int take() {
        if (!available()) return -1;
        RenderSystem.assertOnRenderThread();
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            if (copy == null) {
                copy = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
                copy.setFilterMode(GL11.GL_LINEAR);
            } else if (copy.width != main.width || copy.height != main.height) {
                copy.resize(main.width, main.height, Minecraft.ON_OSX);
                copy.setFilterMode(GL11.GL_LINEAR);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, copy.width, copy.height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            return copy.getColorTextureId();
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Could not copy the frame; refraction and double vision are off", failure);
            return -1;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
        }
    }

    /** The copy's size in pixels (the main target's when last taken). */
    public static int width() { return copy == null ? 1 : copy.width; }

    public static int height() { return copy == null ? 1 : copy.height; }
}
