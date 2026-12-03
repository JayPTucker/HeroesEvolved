package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3f;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FlightPoseRenderer {
    private static final float HEAD_LOOK_UP_DEGREES = -40.0F;
    private static final Set<Integer> POSED_ENTITIES = new HashSet<>();
    private static final Map<Integer, Float> WALK_SPEEDS = new HashMap<>();
    private static final Map<Integer, BodyYaw> BODY_YAWS = new HashMap<>();
    private static final Map<Integer, HeadOrientation> HEAD_ORIENTATIONS =
            new HashMap<>();
    private static final Map<Integer, FlightAnimation> ANIMATIONS = new HashMap<>();

    private FlightPoseRenderer() {
    }

    /** One eased body frame for the flyer, cargo and a carried player's camera, regardless of render order. */
    public static BodyPose frame(Player player, float partialTick) {
        if (player.getVehicle() instanceof CarryAnchorEntity) {
            ANIMATIONS.remove(player.getId());
            return null;
        }
        boolean active = shouldUseFlightPose(player);
        FlightAnimation animation = ANIMATIONS.get(player.getId());
        if (!active && animation == null) {
            return null;
        }

        double time = player.level().getGameTime() + partialTick;
        if (animation != null && animation.time == time) return animation.frame;
        if (animation == null) {
            animation = new FlightAnimation(time - 1, player.getXRot());
            ANIMATIONS.put(player.getId(), animation);
        }
        float elapsed = (float) Math.clamp(time - animation.time, 0, 2);
        animation.time = time;
        float blend = 1 - (float) Math.exp(-elapsed * .48F);
        animation.amount = Mth.lerp(blend, animation.amount, active ? 1 : 0);
        if (player.onGround() || !player.isAlive()) animation.amount = 0;
        if (animation.amount < .01F) {
            if (!active) ANIMATIONS.remove(player.getId());
            animation.frame = null;
            return null;
        }

        float viewYaw = FlightVisualGeometry.yaw(player,
                ClientFlightVisualState.isCycloneActive(player.getId()), partialTick);
        float renderPitch = FlightVisualGeometry.pitch(player, partialTick);
        int id = player.getId();
        boolean pyro = ClientFlightVisualState.isPyroFlight(id);
        boolean rolling = ClientFlightVisualState.isRolling(id);
        Vec3 velocity = FlightVisualGeometry.travel(player);
        if (velocity.lengthSqr() > .15) {
            if (velocity.horizontalDistanceSqr() > .02)
                viewYaw = (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
            renderPitch = (float) Math.toDegrees(Math.atan2(-velocity.y, velocity.horizontalDistance()));
        }
        animation.pitch = Mth.lerp(blend, animation.pitch, renderPitch);
        float turn = Mth.wrapDegrees(player.getYRot() - player.yRotO);
        float speed = (float) Math.clamp(velocity.length() / 1.8, 0, 1);
        float headingError = pyro ? 0 : Mth.wrapDegrees(player.getYRot() - viewYaw);
        float bank = Mth.clamp(-turn * 2.4F - headingError * .4F, -35, 35) * speed;
        if (ClientFlightVisualState.isCycloneActive(id) && speed > .2F) bank = -32;
        if (rolling || ClientFlightVisualState.isPlunging(id)) bank = 0;
        animation.bank = Mth.lerp(blend, animation.bank, bank);
        float roll = 0;
        float flip = 0;
        if (rolling) {
            float progress = Mth.clamp(ClientFlightVisualState.rollProgress(player.getId()) + partialTick / 12F, 0, 1);
            float spun = progress * progress * (3 - 2 * progress) * 360;
            // A backflip turns the body head-back over the top; a roll turns it about its own length.
            if (ClientFlightVisualState.isFlipping(id)) flip = -spun;
            else roll = spun * ClientFlightVisualState.rollDirection(player.getId());
        }
        // Skyhook's spin turns the whole body, and the load with it, round to the throw's direction; afterwards it
        // unwinds to the facing instead of snapping back.
        if (ClientFlightVisualState.isSkyhookSpinning(id)) {
            animation.spin = FlightVisualGeometry.skyhookSpin(viewYaw, ClientFlightVisualState.skyhookDirection(id),
                    ClientFlightVisualState.phaseAge(id, player.level().getGameTime(), partialTick));
        } else if (animation.spin != 0) {
            animation.spin = Mth.lerp(blend, Mth.wrapDegrees(animation.spin), 0);
            if (Math.abs(animation.spin) < .5F) animation.spin = 0;
        }
        viewYaw += animation.spin;
        animation.frame = new BodyPose(viewYaw, (90 + animation.pitch) * animation.amount + flip,
                animation.bank * animation.amount + roll, animation.amount);
        return animation.frame;
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        BodyPose frame = frame(player, event.getPartialTick());
        if (frame == null) return;
        float bodyYaw = frame.bodyYaw();
        float viewPitch = player.getXRot();

        // Minecraft's upright player model faces the opposite direction once
        // it is pitched horizontal, so Flight uses the inverted yaw to keep
        // the head leading and the feet trailing behind.
        BODY_YAWS.put(
                player.getId(),
                new BodyYaw(player.yBodyRot, player.yBodyRotO)
        );
        player.yBodyRot = bodyYaw;
        player.yBodyRotO = bodyYaw;

        // Keep the head aligned with the Flight body. Without this, vanilla
        // applies the look pitch a second time and the head bends unnaturally
        // when the player dives or climbs.
        HEAD_ORIENTATIONS.put(
                player.getId(),
                new HeadOrientation(
                        player.yHeadRot,
                        player.yHeadRotO,
                        viewPitch,
                        player.xRotO
                )
        );
        // Keep the head centered with the body, then lift it slightly so the
        // player looks ahead rather than directly along the body's flat axis.
        float headYaw = bodyYaw + 0.0F;
        player.setYHeadRot(headYaw);
        player.yHeadRotO = headYaw;
        float headPitch = Mth.lerp(frame.amount(), viewPitch, HEAD_LOOK_UP_DEGREES);
        player.setXRot(headPitch);
        player.xRotO = headPitch;

        // PlayerRenderer applies body yaw after this event. The two yaw
        // rotations make the pitch relative to the direction the player faces,
        // rather than relative to the world's north/south axis.
        event.getPoseStack().pushPose();
        frame.apply(event.getPoseStack(), bodyYaw);

        // Stop vanilla's walk cycle for this render pass so the legs remain
        // straight instead of appearing to run while the player is flying.
        WALK_SPEEDS.put(player.getId(), player.walkAnimation.speed());
        player.walkAnimation.setSpeed(0.0F);
        // speed(partialTick) interpolates from the previous speed. Updating
        // after setting zero clears that previous value too.
        player.walkAnimation.update(0.0F, 1.0F);
        POSED_ENTITIES.add(player.getId());
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (POSED_ENTITIES.remove(event.getEntity().getId())) {
            Float originalWalkSpeed = WALK_SPEEDS.remove(
                    event.getEntity().getId()
            );

            if (originalWalkSpeed != null) {
                event.getEntity().walkAnimation.setSpeed(originalWalkSpeed);
            }

            BodyYaw originalBodyYaw = BODY_YAWS.remove(
                    event.getEntity().getId()
            );

            if (originalBodyYaw != null) {
                event.getEntity().yBodyRot = originalBodyYaw.current();
                event.getEntity().yBodyRotO = originalBodyYaw.previous();
            }

            HeadOrientation originalHead = HEAD_ORIENTATIONS.remove(
                    event.getEntity().getId()
            );

            if (originalHead != null) {
                event.getEntity().setYHeadRot(originalHead.currentYaw());
                event.getEntity().yHeadRotO = originalHead.previousYaw();
                event.getEntity().setXRot(originalHead.currentPitch());
                event.getEntity().xRotO = originalHead.previousPitch();
            }

            event.getPoseStack().popPose();
        }
    }

    private static boolean shouldUseFlightPose(Player player) {
        int id = player.getId();
        return ClientFlightVisualState.isFlightActive(id)
                && (!ClientFlightVisualState.isDiving(id) || ClientFlightVisualState.isPyroFlight(id)
                    || ClientFlightVisualState.isPlunging(id))
                && !player.onGround();
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        ANIMATIONS.clear();
        POSED_ENTITIES.clear();
        WALK_SPEEDS.clear();
        BODY_YAWS.clear();
        HEAD_ORIENTATIONS.clear();
    }

    private static final class FlightAnimation {
        private double time;
        private float amount;
        private float pitch;
        private float bank;
        private float spin;
        private BodyPose frame;

        private FlightAnimation(double time, float pitch) {
            this.time = time;
            this.pitch = pitch;
        }
    }

    public record BodyPose(float yaw, float pitch, float bank, float amount) {
        public float bodyYaw() { return yaw + 180 * amount; }

        private void apply(PoseStack stack, float uprightYaw) {
            stack.translate(0, FlightVisualGeometry.PIVOT_HEIGHT, 0);
            stack.mulPose(Axis.YP.rotationDegrees(-yaw));
            stack.mulPose(Axis.XP.rotationDegrees(pitch));
            stack.mulPose(Axis.YP.rotationDegrees(bank));
            stack.mulPose(Axis.YP.rotationDegrees(uprightYaw));
            stack.translate(0, -FlightVisualGeometry.PIVOT_HEIGHT, 0);
        }

        /** Rotates an upright carry in world space by exactly the flyer's completed model rotation. */
        public void applyToCarry(PoseStack stack, float carrierYaw) { apply(stack, carrierYaw); }

        public Vec3 carryPosition(Vec3 offset, float carrierYaw) {
            PoseStack stack = new PoseStack();
            applyToCarry(stack, carrierYaw);
            Vector3f point = stack.last().pose().transformPosition(new Vector3f((float) offset.x,
                    (float) offset.y, (float) offset.z));
            return new Vec3(point.x, point.y, point.z);
        }
    }

    private record BodyYaw(float current, float previous) {
    }

    private record HeadOrientation(
            float currentYaw,
            float previousYaw,
            float currentPitch,
            float previousPitch
    ) {
    }
}
