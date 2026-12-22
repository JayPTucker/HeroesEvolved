package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.entropy.EntropyService;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * Scrap ({@code entropy/EntropyNodes}): what fell off their foes, in the bearer's fist as one crooked blade. Plates of
 * whatever it was, no two at the same angle, rusted to each other. It is drawn on the arm itself, so it goes where the hand
 * goes in every gesture, in third person and in your own hand.
 */
final class ScrapBlade {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** Along the blade, across it, half length, half width, half thickness (pixels), turn and lean (degrees), and what it was. */
    private static final float[][] PLATES = {
            {1.8F, .1F, 2.2F, 1.15F, .5F, 4, 3, 0}, {4.6F, -.5F, 2.1F, 1.5F, .38F, -9, -6, 1}, {7.2F, .35F, 2.2F, 1.2F, .45F, 8, 7, 2}, {9.6F, -.25F, 1.9F, 1.35F, .34F, -13, -4, 0}, {12.2F, .5F, 2, .9F, .4F, 6, 8, 1}, {14.4F, .2F, 1.4F, .5F, .3F, 22, 0, 2}};
    private static final int[] BODY = {Ageing.RUST, 0x6B5A4E, Ageing.RUST_L}, SPOTS = {Ageing.RUST_L, Ageing.RUST_D, Ageing.VERD};

    private ScrapBlade() {}

    static boolean shows(LivingEntity e) {
        ClientReserves.Held held = ClientReserves.get(e.getId(), "entropy");
        return held != null && held.eased(EntropyService.SCRAP, 1) > .02F && e.getMainHandItem().isEmpty();
    }

    /** On an arm whose pose is set but not yet on {@code pose}. {@code side} 1 for the right arm. */
    static void draw(LivingEntity e, PoseStack pose, MultiBufferSource buffers, int light, ModelPart arm, float side, float partial, boolean resting) {
        ClientReserves.Held held = ClientReserves.get(e.getId(), "entropy");
        if (held == null) return;
        float k = held.eased(EntropyService.SCRAP, partial);
        if (k <= .02F) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entitySolid(WHITE));
        pose.pushPose();
        arm.translateAndRotate(pose);
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        pose.translate(-side, 9.4F, 0);
        // Out of the front of the fist and a little up, as a sword is carried.
        // Your own empty hand at rest is held palm up by vanilla, so there it has to be turned to stand beside the view.
        if (resting) { pose.mulPose(Axis.YP.rotationDegrees(30 * side)); pose.mulPose(Axis.XP.rotationDegrees(56)); }
        else pose.mulPose(Axis.XP.rotationDegrees(-22));
        box(pose, out, light, 0, 0, 1.2F, .55F, .75F, 2.6F, 0x3B2A1B);
        for (int i = 0; i < 3; i++) box(pose, out, light, 0, 0, -.2F + 1.3F * i, .68F, .86F, .28F, 0x5A4630);
        pose.pushPose();
        pose.translate(0, .2F, -1.7F);
        pose.mulPose(Axis.XP.rotationDegrees(9));
        box(pose, out, light, 0, 0, 0, .7F, 2.3F, .5F, Ageing.RUST_D);
        box(pose, out, light, 0, -1.5F, -.1F, .85F, .5F, .62F, Ageing.VERD_D);
        pose.popPose();
        for (int i = 0; i < PLATES.length; i++) {
            float[] p = PLATES[i];
            // Each plate goes on after the one before it, and comes off in the same order.
            float on = Math.clamp(k * PLATES.length - i, 0, 1);
            if (on <= 0) break;
            pose.pushPose();
            pose.translate(0, p[1], -2 - p[0]);
            pose.mulPose(Axis.XP.rotationDegrees(p[5] + 40 * (1 - on)));
            pose.mulPose(Axis.YP.rotationDegrees(p[6]));
            pose.scale(on, on, on);
            int body = BODY[(int) p[7]];
            box(pose, out, light, 0, 0, 0, p[4], p[3], p[2], body);
            // The ground edge of it, bright where it has been rubbed.
            box(pose, out, light, 0, p[3], 0, p[4] * .45F, .28F, p[2] * .96F, 0xB9AFA2);
            for (int s = 0; s < 4; s++) {
                float u = (Ageing.hash(i * 7 + s, 3) - .5F) * 1.5F * p[2], v = (Ageing.hash(i * 7 + s, 5) - .5F) * 1.3F * p[3];
                box(pose, out, light, 0, v, u, p[4] + .06F, .3F + .3F * Ageing.hash(i + s, 7), .35F + .4F * Ageing.hash(i + s, 9), SPOTS[(i + s) % 3 == 2 ? s % 2 == 0 ? 2 : 1 : (i + s) % 3]);
            }
            // A bolt through two of them.
            if (i % 2 == 0) box(pose, out, light, 0, 0, -p[2] + .5F, p[4] + .3F, .32F, .32F, 0x8C8379);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void box(PoseStack pose, VertexConsumer out, int light, float x, float y, float z, float hx, float hy, float hz, int rgb) {
        PoseStack.Pose m = pose.last();
        int argb = 0xFF000000 | rgb;
        for (Direction d : Direction.values()) {
            float nx = d.getStepX(), ny = d.getStepY(), nz = d.getStepZ();
            // Two directions along the face, wound so it faces out.
            float ux = d.getAxis() == Direction.Axis.X ? 0 : 1, uz = d.getAxis() == Direction.Axis.X ? 1 : 0;
            float vx = 0, vy = d.getAxis() == Direction.Axis.Y ? 0 : 1, vz = d.getAxis() == Direction.Axis.Y ? 1 : 0;
            boolean flip = (ux * (vy * nz - vz * ny) - 0 * (vx * nz - vz * nx) + uz * (vx * ny - vy * nx)) < 0;
            for (int i = 0; i < 4; i++) {
                int q = flip ? 3 - i : i;
                float u = q == 0 || q == 3 ? -1 : 1, v = q < 2 ? -1 : 1;
                out.addVertex(m, x + (nx + ux * u + vx * v) * hx, y + (ny + vy * v) * hy, z + (nz + uz * u + vz * v) * hz).setColor(argb).setUv(u * .5F + .5F, v * .5F + .5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, nx, ny, nz);
            }
        }
    }
}
