package com.jayptucker.heroesevolved.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Hugh's cap: black serge, a band round it, a peak that has been sat on, and the railway's brass in front. On his head, in his hand ({@link StoryActorRenderer}), or on the
 * ground where he dropped it ({@code client/reborn/NineFifteenFilm}): the same few boxes each time, so it is there whichever of those it is.
 */
public final class HughsCap {
    private static final ResourceLocation PLAIN = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SERGE = 0xFF2B2D33, TOP = 0xFF363941, BAND = 0xFF1C1E23, PEAK = 0xFF121316, BRASS = 0xFFC79A4B;

    private HughsCap() {}

    /** {@code pose} is his head's own: y down, and he looks along -z. */
    static void worn(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, -6.2F / 16, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-4));
        draw(pose, buffers, light);
        pose.popPose();
    }
    /** {@code pose} is his right arm's: he has it by the brim, and the other hand has the other side of it. */
    static void held(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(3.2F / 16, 11.2F / 16, -1.4F / 16);
        pose.mulPose(Axis.ZP.rotationDegrees(-26));
        pose.mulPose(Axis.XP.rotationDegrees(62));
        draw(pose, buffers, light);
        pose.popPose();
    }
    /** On the ground at the origin of {@code pose}, the right way up; y is up there. */
    public static void lies(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(.9375F, -.9375F, -.9375F);
        draw(pose, buffers, light);
        pose.popPose();
    }

    /** Its band goes round the origin. In sixteenths, y down. */
    private static void draw(PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(PLAIN));
        PoseStack.Pose at = pose.last();
        box(at, out, light, -4.4F, -2, -4.4F, 4.4F, 0, 4.4F, BAND);
        box(at, out, light, -5, -3.5F, -5, 5, -1.9F, 4.9F, SERGE);
        box(at, out, light, -4.5F, -4, -4.2F, 4.5F, -3.5F, 4.4F, TOP);
        box(at, out, light, -3.7F, -.75F, -7, 3.7F, -.1F, -4.4F, PEAK);
        box(at, out, light, -.9F, -2.3F, -5.3F, .9F, -.9F, -4.3F, BRASS);
    }
    private static void box(PoseStack.Pose pose, VertexConsumer out, int light, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        side(pose, out, light, c, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        side(pose, out, light, c, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        side(pose, out, light, c, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        side(pose, out, light, c, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        side(pose, out, light, c, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        side(pose, out, light, c, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }
    private static void side(PoseStack.Pose pose, VertexConsumer out, int light, int c, float nx, float ny, float nz, float... at) {
        for (int i = 0; i < 12; i += 3) out.addVertex(pose, at[i] / 16, at[i + 1] / 16, at[i + 2] / 16).setColor(c).setUv(.5F, .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
