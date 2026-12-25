package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Stepping through a breach into another world. The game has to throw one world away and load the other, which shows as a stop
 * and a "Loading terrain" screen. The last thing they saw is the far side, filling the doorway: that picture is held, the
 * rings of the door they are passing slide out past their eyes, and it melts into the real place once that is there to see.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BreachCover {
    /** Blocks from a door into another world at which each frame is kept, in case it is the last; ticks to melt away. */
    private static final double NEAR = 2.2;
    private static final int MELT = 9, GIVE_UP = 40, LONGEST = 240;
    private static @Nullable RenderTarget kept;
    private static boolean fresh;
    private static double beganAt = -1000, meltAt = -1000;
    private static @Nullable ClientLevel left;
    private static boolean on;
    /** Through a real door (vibe/Doorway): no breach's rings go past. */
    private static boolean doorway;

    private BreachCover() {}

    private static double now() { return net.minecraft.Util.getMillis() / 50.0; }

    /** Their eye has met a door into another world. */
    public static void begin(boolean door) {
        if (on || !fresh || kept == null) return;
        on = true;
        doorway = door;
        beganAt = now(); meltAt = -1000;
        left = Minecraft.getInstance().level;
    }

    public static boolean showing() { return on; }

    /** The land as it was just drawn, without the hand or the gauges, for as long as they stand at such a door. */
    @SubscribeEvent public static void keep(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || on) return;
        fresh = false;
        for (BreachViewPayload door : BreachViewClient.doors())
            fresh |= door.route() == BreachViewPayload.ROUTE_OTHER_WORLD && door.center().distanceToSqr(event.getCamera().getPosition()) < NEAR * NEAR;
        if (!fresh) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (kept == null) kept = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        else if (kept.width != main.width || kept.height != main.height) kept.resize(main.width, main.height, Minecraft.ON_OSX);
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, kept.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_NEAREST);
        main.bindWrite(false);
    }

    @SubscribeEvent public static void overWorld(RenderGuiEvent.Pre event) { if (on) draw(event.getGuiGraphics()); }

    /** The loading screen never shows: the picture under it is the place they are stepping into. */
    @SubscribeEvent public static void overLoading(ScreenEvent.Render.Pre event) {
        if (on && event.getScreen() instanceof ReceivingLevelScreen) { draw(event.getGuiGraphics()); event.setCanceled(true); }
    }

    private static void draw(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        double age = now() - beganAt;
        boolean there = mc.level != null && mc.level != left && mc.player != null && !(mc.screen instanceof ReceivingLevelScreen)
                && (mc.levelRenderer.isSectionCompiled(BlockPos.containing(mc.player.getEyePosition())) || age > 60);
        // The door turned out to be shut, or the world never came: let them see where they are.
        if (meltAt < 0 && (there || mc.level == left && age > GIVE_UP || age > LONGEST)) meltAt = now();
        float melted = meltAt < 0 ? 0 : (float) Mth.clamp((now() - meltAt) / MELT, 0, 1);
        if (melted >= 1 || kept == null) { on = false; left = null; return; }
        float w = gui.guiWidth(), h = gui.guiHeight(), alpha = 1 - melted * melted * (3 - 2 * melted);
        gui.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Matrix4f at = gui.pose().last().pose();
        // Slowly on into it, so it never stands still.
        float in = (float) Math.min(.06, age * .0025) + melted * .05F, u = in / 2;
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, kept.getColorTextureId());
        BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        quad.addVertex(at, 0, h, 0).setUv(u, u).setColor(1, 1, 1, alpha);
        quad.addVertex(at, w, h, 0).setUv(1 - u, u).setColor(1, 1, 1, alpha);
        quad.addVertex(at, w, 0, 0).setUv(1 - u, 1 - u).setColor(1, 1, 1, alpha);
        quad.addVertex(at, 0, 0, 0).setUv(u, 1 - u).setColor(1, 1, 1, alpha);
        BufferUploader.drawWithShader(quad.buildOrThrow());
        // The door's own rings, sliding out past the eye.
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        for (int i = 0; i < 3 && !doorway; i++) {
            double k = (age * .055 + i / 3.0) % 1;
            ring(at, w, h, (float) (.35 + k * .75), (float) (.42 * Math.sin(k * Math.PI)) * alpha, i % 2 == 0 ? 0x7FE8E0 : 0x4F7BFF, age);
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /** A standing wave round the edge of the sight: still points and lobes, like the rim of the door. */
    private static void ring(Matrix4f at, float w, float h, float size, float alpha, int color, double age) {
        if (alpha <= .01F) return;
        float r = (color >> 16 & 255) / 255F, g = (color >> 8 & 255) / 255F, b = (color & 255) / 255F, rx = w * .75F * size, ry = h * .85F * size;
        int steps = 96;
        BufferBuilder strip = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * 2 * i / steps, swing = 1 + .05 * Math.cos(a * 6) * Math.cos(age * .8);
            float x = (float) (Math.cos(a) * swing), y = (float) (Math.sin(a) * swing), wide = .035F;
            strip.addVertex(at, w / 2 + x * rx, h / 2 + y * ry, 0).setColor(r, g, b, alpha);
            strip.addVertex(at, w / 2 + x * rx * (1 + wide), h / 2 + y * ry * (1 + wide), 0).setColor(r, g, b, 0);
        }
        BufferUploader.drawWithShader(strip.buildOrThrow());
    }
}
