package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * The head a beheading takes ({@code gifted/Beheading}, {@code Piece.GIFT_BEHEAD}): the dying body is drawn without its
 * head, and the real head (its own model part and skin) is thrown off the neck, away from the swing, tumbling, bouncing
 * once and rolling to rest before it sinks away. {@code GiftArt} draws the cut and the blood, following {@link #head}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class Beheadings {
    /** The head as it was on the body: its model part (shared with the renderer) and skin, and which way it faced. */
    private record Prop(ModelPart head, ResourceLocation skin, float yaw) {}

    /** Where a thrown head is: its middle, its tumble about {@code axis}, and its size (1, shrinking to 0 as it goes). */
    public record Flight(Vec3 at, Vec3 axis, float spin, float size) {}

    /** About half a head (illagers and villagers have ten-pixel heads), for where it sits above the neck and the floor. */
    static final double HALF = .31;
    /** It rests from here, then sinks away by the piece's end. */
    private static final float SINK = 40;

    private static final Map<Long, Prop> PROPS = new HashMap<>();
    private static ModelPart hidden;

    private Beheadings() {}

    private static long key(Active a) { return a.start() * 31 + a.entity(); }

    /**
     * The thrown head at {@code t} ticks: from the neck, away from the swing, up and over, tumbling forward. It lands on
     * the floor its body stood on, bounces once and rolls. A pure function of the piece, so every viewer sees the same.
     * shortcut: the floor is the body's own feet level, not the ground under the head; check blocks if heads float off ledges.
     */
    public static Flight head(Active a, float t) {
        float k = Math.max(0, t);
        int whole = (int) k;
        double[] now = step(a, whole), next = step(a, whole + 1);
        float f = k - whole;
        Vec3 at = new Vec3(Mth.lerp(f, now[0], next[0]), Mth.lerp(f, now[1], next[1]), Mth.lerp(f, now[2], next[2]));
        float spin = (float) Mth.lerp(f, now[3], next[3]);
        float size = 1 - Math.clamp((k - SINK) / (Piece.GIFT_BEHEAD.ticks - SINK), 0, 1);
        at = at.add(0, -(1 - size) * HALF, 0);
        Vec3 away = away(a);
        return new Flight(at, away.cross(Canvas.UP).normalize(), spin, size);
    }

    /** Away from the swing, level, turned a little by the seed. */
    static Vec3 away(Active a) {
        Vec3 d = a.facing().scale(-1);
        return d.yRot((Canvas.hash(a.seed(), 7) - .5F) * .7F);
    }

    /** Position (x, y, z) and tumble after {@code ticks} whole ticks. */
    private static double[] step(Active a, int ticks) {
        Vec3 away = away(a);
        double x = a.origin().x, y = a.origin().y + HALF, z = a.origin().z, floor = a.origin().y - a.scale() + HALF;
        double vx = away.x * .17, vy = .34, vz = away.z * .17, spin = 0;
        boolean bounced = false;
        for (int i = 0; i < Math.min(ticks, Piece.GIFT_BEHEAD.ticks); i++) {
            vy -= .05;
            x += vx; y += vy; z += vz;
            boolean ground = false;
            if (y <= floor) {
                y = floor;
                ground = true;
                if (!bounced && vy < -.08) { vy = -vy * .35; vx *= .6; vz *= .6; bounced = true; ground = false; }
                else vy = 0;
            }
            if (ground) { vx *= .78; vz *= .78; spin += Math.sqrt(vx * vx + vz * vz) / HALF; }
            else spin += .55;
        }
        return new double[] {x, y, z, spin};
    }

    /** A body with a beheading bound to it is drawn without its head; the head's model and skin are kept for the throw. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity body = event.getEntity();
        Active a = SetPieceClient.boundTo(Piece.GIFT_BEHEAD, body.getId());
        if (a == null || !(event.getRenderer().getModel() instanceof HeadedModel headed)) return;
        ModelPart head = headed.getHead();
        PROPS.computeIfAbsent(key(a), k -> new Prop(head, ((LivingEntityRenderer) event.getRenderer()).getTextureLocation(body), body.yHeadRot));
        head.visible = false;
        hidden = head;
    }

    @SubscribeEvent
    public static void post(RenderLivingEvent.Post<?, ?> event) {
        if (hidden != null) { hidden.visible = true; hidden = null; }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (PROPS.isEmpty()) return;
        java.util.Set<Long> live = new java.util.HashSet<>();
        for (Active a : SetPieceClient.running(Piece.GIFT_BEHEAD)) live.add(key(a));
        PROPS.keySet().retainAll(live);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || PROPS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Active a : SetPieceClient.running(Piece.GIFT_BEHEAD)) {
            Prop prop = PROPS.get(key(a));
            if (prop == null) continue;
            Flight f = head(a, a.age(partial));
            if (f.size() <= .01F) continue;
            RenderType type = RenderType.entityCutoutNoCull(prop.skin());
            PoseStack stack = new PoseStack();
            stack.translate(f.at().x - camera.x, f.at().y - camera.y, f.at().z - camera.z);
            stack.mulPose(Axis.of(f.axis().toVector3f()).rotation(f.spin()));
            stack.mulPose(Axis.YP.rotationDegrees(180 - prop.yaw()));
            float s = f.size();
            // Model space is upside down (as LivingEntityRenderer draws it); the head hangs above its pivot, so lift it to its middle.
            stack.scale(-s, -s, s);
            stack.translate(0, HALF, 0);
            ModelPart head = prop.head();
            PartPose was = head.storePose();
            boolean shown = head.visible;
            try {
                head.visible = true;
                head.setPos(0, 0, 0);
                head.setRotation(0, 0, 0);
                head.render(stack, buffers.getBuffer(type), LevelRenderer.getLightColor(mc.level, BlockPos.containing(f.at())), OverlayTexture.NO_OVERLAY);
                buffers.endBatch(type);
            } finally {
                head.loadPose(was);
                head.visible = shown;
            }
        }
    }
}
