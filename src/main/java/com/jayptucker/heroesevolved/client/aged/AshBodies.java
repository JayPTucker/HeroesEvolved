package com.jayptucker.heroesevolved.client.aged;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A body that has gone all to ash, standing as it stood: its own shape and everything it wore, in ash and nothing else.
 * It is drawn by its own renderer, whose colours are thrown away; what is kept is the layer {@link AgedSkin} paints over
 * them. The body itself may be dead and gone from the world: the client holds on to it for as long as the shape stands.
 */
public final class AshBodies {
    /** How far it has turned to ash, and how much of it has fallen away from the top down, 0 to 1. */
    record Turn(float ash, float fallen) {}
    private static @Nullable Turn drawing;

    /** Swallows whatever isn't ash. */
    static final VertexConsumer NONE = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };
    private record Only(MultiBufferSource inner) implements MultiBufferSource {
        @Override public VertexConsumer getBuffer(RenderType type) { return AgedSkin.ours(type) ? inner.getBuffer(type) : NONE; }
    }

    /** Bodies whose own drawing the shape of ash stands in for, and until when. */
    private static final java.util.Map<Integer, Long> HIDDEN = new java.util.HashMap<>();

    private AshBodies() {}

    /** Leaves the dying body itself undrawn until {@code until} (game time): it would lie down and turn red under its own ash. */
    public static void hides(LivingEntity body, long until) { HIDDEN.put(body.getId(), until); }

    /** Whether a shape of ash stands where this body died. */
    public static boolean standsFor(LivingEntity body) { return HIDDEN.containsKey(body.getId()); }

    @net.neoforged.fml.common.EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = net.neoforged.api.distmarker.Dist.CLIENT)
    static final class Keeper {
        private Keeper() {}
        @net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
        public static void render(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
            if (HIDDEN.isEmpty() || drawing != null) return;
            Long until = HIDDEN.get(event.getEntity().getId());
            if (until == null) return;
            if (event.getEntity().level().getGameTime() > until || event.getEntity().isAlive()) HIDDEN.remove(event.getEntity().getId());
            else event.setCanceled(true);
        }
    }

    static @Nullable Turn drawing() { return drawing; }
    /** Whether a shape of ash is being drawn now, by the renderer of the body it was. */
    public static boolean busy() { return drawing != null; }

    /**
     * Draws the shape with its feet at {@code at}, facing {@code yaw}, tipped {@code tip} radians toward {@code way} about its feet.
     * {@code pose} is the world's, from the camera.
     */
    public static void draw(LivingEntity was, Vec3 at, float yaw, float ash, float fallen, float tip, Vec3 way, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || fallen >= 1 || drawing != null) return;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        double x = was.getX(), y = was.getY(), z = was.getZ(), xo = was.xo, yo = was.yo, zo = was.zo;
        float[] turns = {was.getYRot(), was.yRotO, was.yBodyRot, was.yBodyRotO, was.yHeadRot, was.yHeadRotO, was.getXRot(), was.xRotO};
        int death = was.deathTime, hurt = was.hurtTime;
        // Its head stays turned the way it was looking, as far as a neck goes.
        float look = net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(was.yHeadRot - was.yBodyRot), -50, 50);
        drawing = new Turn(ash, fallen);
        pose.pushPose();
        try {
            was.setPos(at.x, at.y, at.z); was.xo = at.x; was.yo = at.y; was.zo = at.z;
            was.setYRot(yaw); was.yRotO = yaw; was.yBodyRot = was.yBodyRotO = yaw; was.yHeadRot = was.yHeadRotO = yaw + look; was.xRotO = was.getXRot();
            was.deathTime = 0; was.hurtTime = 0;
            pose.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
            if (Math.abs(tip) > .001F) { Vector3f axis = new Vector3f((float) way.z, 0, (float) -way.x); if (axis.lengthSquared() > 1e-6F) pose.mulPose(new Quaternionf().rotateAxis(tip, axis.normalize())); }
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at.x, at.y + was.getBbHeight() * .6, at.z));
            mc.getEntityRenderDispatcher().getRenderer(was).render(was, yaw, 1, pose, ash < 1 ? buffers : new Only(buffers), light);
        } finally {
            pose.popPose();
            drawing = null;
            was.setPos(x, y, z); was.xo = xo; was.yo = yo; was.zo = zo;
            was.setYRot(turns[0]); was.yRotO = turns[1]; was.yBodyRot = turns[2]; was.yBodyRotO = turns[3]; was.yHeadRot = turns[4]; was.yHeadRotO = turns[5]; was.setXRot(turns[6]); was.xRotO = turns[7];
            was.deathTime = death; was.hurtTime = hurt;
        }
    }
}
