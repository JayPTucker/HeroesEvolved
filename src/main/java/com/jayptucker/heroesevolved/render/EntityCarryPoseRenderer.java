package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.CarryVisuals;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws cargo where the carrier's arms actually are. The model is placed from the carrier's own
 * interpolated position and facing every frame (never from the cargo's lagging one), so it stays
 * locked to the arms while walking and turning:
 * <ul>
 *   <li>A person lies back across both arms, a bridal carry, legs folded over the right arm.</li>
 *   <li>Anything smaller is held against the chest, facing the carrier's left.</li>
 *   <li>A big Skyhook lift is held up over the head.</li>
 * </ul>
 * The carrier's body is turned with their view while carrying, so the arms never point away from
 * what they hold.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EntityCarryPoseRenderer {
    private static final Map<Integer, BodyYaw> CARRIER_YAWS = new HashMap<>();

    private EntityCarryPoseRenderer() {}

    // Last, so a handler that hides or replaces this body has already spoken (see PoseBracket).
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        // A carrier faces what it is holding: its body turns with its head. Kept once, when a body copy draws it again
        // inside its own render.
        if (CarryVisuals.isCarrying(entity)
                && !(entity instanceof Player player && FlightPoseRenderer.frame(player, event.getPartialTick()) != null)) {
            BodyYaw held = CARRIER_YAWS.get(entity.getId());
            if (held == null || held.entity != entity) {
                CARRIER_YAWS.put(entity.getId(), held = new BodyYaw(entity, entity.yBodyRot, entity.yBodyRotO));
                entity.yBodyRot = entity.getYRot();
                entity.yBodyRotO = entity.yRotO;
            }
            held.depth++;
        }
        applyCarryPose(entity, event.getPoseStack(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onRenderLivingPost(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        PoseBracket.close(event.getPoseStack(), entity, PoseBracket.Kind.LIVING);
        BodyYaw yaw = CARRIER_YAWS.get(entity.getId());
        if (yaw == null || yaw.entity != entity || --yaw.depth > 0) return;
        CARRIER_YAWS.remove(entity.getId());
        entity.yBodyRot = yaw.current;
        entity.yBodyRotO = yaw.previous;
    }

    /** A render cancelled after its Pre never reaches Post: give carriers their own body yaw back once the frame is drawn. */
    @SubscribeEvent
    public static void frameDrawn(RenderFrameEvent.Post event) {
        if (CARRIER_YAWS.isEmpty()) return;
        for (BodyYaw yaw : CARRIER_YAWS.values()) { yaw.entity.yBodyRot = yaw.current; yaw.entity.yBodyRotO = yaw.previous; }
        CARRIER_YAWS.clear();
    }

    private static Vec3 renderPosition(Entity entity, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, entity.xOld, entity.getX()), Mth.lerp(partialTick, entity.yOld, entity.getY()),
                Mth.lerp(partialTick, entity.zOld, entity.getZ()));
    }

    private static void applyCarryPose(LivingEntity entity, PoseStack poseStack, float partialTick) {
        if (HeftPoses.pose(entity, poseStack, partialTick) || !(entity.getVehicle() instanceof CarryAnchorEntity anchor)) return;
        Entity carrier = anchor.getVehicle();
        if (carrier == null || carrier.isRemoved()) return;
        float carrierYaw = Mth.rotLerp(partialTick, carrier.yRotO, carrier.getYRot());
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        CarryGeometry.Hold hold = anchor.hold();
        int side = CarryGeometry.side(carrier);
        Vec3 local = CarryGeometry.pivot(hold, carrier.getBbWidth(), carrier.getBbHeight(), entity.getBbWidth(), entity.getBbHeight(), side);
        // In the carrier's own view, keep the hold below the crosshair like the first-person hands.
        if (hold != CarryGeometry.Hold.OVERHEAD && CarryVisuals.isLocalFirstPersonCarrier(carrier))
            local = local.add(0, -.24, .31);
        Vec3 offset = renderPosition(carrier, partialTick).subtract(renderPosition(entity, partialTick));

        PoseBracket.open(poseStack, entity, PoseBracket.Kind.LIVING);
        poseStack.translate(offset.x, offset.y, offset.z);
        if (carrier instanceof Player player && !CarryVisuals.isLocalFirstPersonCarrier(carrier)) {
            var flight = FlightPoseRenderer.frame(player, partialTick);
            if (flight != null) flight.applyToCarry(poseStack, carrierYaw);
        }
        Vec3 pivot = CarryGeometry.rotate(local, carrierYaw);
        poseStack.translate(pivot.x, pivot.y, pivot.z);
        // Into the carrier's frame: x to their left, y up, z forward.
        poseStack.mulPose(Axis.YP.rotationDegrees(-carrierYaw));
        switch (hold) {
            case ARMS -> {
                // Reclined across the arms, head up toward the left shoulder, face turned a little toward the carrier.
                poseStack.mulPose(Axis.ZP.rotationDegrees((float) CarryGeometry.RECLINE_DEGREES * side));
                poseStack.mulPose(Axis.XP.rotationDegrees(-110));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-90 * side));
                poseStack.translate(0, -CarryGeometry.HIP_HEIGHT, 0);
            }
            case CRADLE -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(90 * side));
                poseStack.translate(0, -entity.getBbHeight() * .5, 0);
            }
            case OVERHEAD -> poseStack.mulPose(Axis.YP.rotationDegrees(90 * side));
        }
        // The renderer turns the model by its own body yaw next; cancel that so it faces our frame's +z.
        poseStack.mulPose(Axis.YP.rotationDegrees(bodyYaw));
    }

    /**
     * A carried body's name tag stands upright over it. The tag is drawn inside the bent render, so without this it lies on
     * its side with the body (Minecraft Comes Alive shows every villager's name). The bent entry becomes a plain move to a
     * spot just above the carried head; the render's Post writes the entry back as it was.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void nameTag(RenderNameTagEvent event) {
        Entity entity = event.getEntity();
        PoseStack stack = event.getPoseStack();
        if (!(entity.getVehicle() instanceof CarryAnchorEntity) && !HeftPoses.held(entity) || !PoseBracket.bent(stack, entity, PoseBracket.Kind.LIVING)) return;
        PoseStack.Pose top = stack.last();
        Vector3f head = top.pose().transformPosition(0, entity.getBbHeight(), 0, new Vector3f());
        Vec3 tag = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getViewYRot(event.getPartialTick()));
        if (tag == null) return;
        // Vanilla moves up by the attachment and half a block before facing the camera: land that just above the head, wherever the hold puts it.
        top.pose().translation(head.x - (float) tag.x, head.y + .6f - (float) tag.y - .5f, head.z - (float) tag.z);
        top.normal().identity();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        CARRIER_YAWS.clear();
    }

    private static final class BodyYaw {
        private final LivingEntity entity;
        private final float current, previous;
        private int depth;

        private BodyYaw(LivingEntity entity, float current, float previous) {
            this.entity = entity;
            this.current = current;
            this.previous = previous;
        }
    }
}
