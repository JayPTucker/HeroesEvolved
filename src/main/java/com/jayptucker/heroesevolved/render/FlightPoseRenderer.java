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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import com.jayptucker.heroesevolved.ability.ArmPose;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FlightPoseRenderer {
    private static final float HEAD_LOOK_UP_DEGREES = -40.0F;
    /** What each flyer's render has borrowed from them and not yet given back. */
    private static final Map<Integer, Borrowed> BORROWED = new HashMap<>();
    private static final Map<Integer, FlightAnimation> ANIMATIONS = new HashMap<>();

    private static final java.util.Set<ArmPose> UPRIGHT = java.util.EnumSet.of(ArmPose.FLIGHT_HANG, ArmPose.FLIGHT_BRAKE, ArmPose.FLIGHT_BEAT, ArmPose.FLIGHT_CLIMB, ArmPose.FLIGHT_HEEL,
            ArmPose.FLIGHT_RAKE, ArmPose.FLIGHT_STOOP, ArmPose.FLIGHT_STALL, ArmPose.FLIGHT_SPEND, ArmPose.FLIGHT_LIFT);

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

        double time = player.level().getGameTime() + (double) partialTick;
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
        // Some things aren't flying at all: hanging there, stopping dead, a beat of the arms, feet first onto somebody.
        ArmPose pose = com.jayptucker.heroesevolved.network.ClientArmPoseState.get(id);
        animation.stands = Mth.lerp(blend, animation.stands, pose != null && UPRIGHT.contains(pose) ? 1 : 0);
        if (pose == ArmPose.FLIGHT_OUT) {
            // On their back, going round slowly.
            animation.bank = Mth.lerp(blend, animation.bank, 180);
            animation.pitch = Mth.lerp(blend, animation.pitch, 12);
        } else if (pose == ArmPose.FLIGHT_FLIP) {
            float k = Mth.clamp(com.jayptucker.heroesevolved.network.ClientArmPoseState.ageTicks(id) / com.jayptucker.heroesevolved.flight.FlightMotion.FLIPPED, 0, 1);
            viewYaw = Mth.rotLerp(partialTick, player.yRotO, player.getYRot());
            animation.pitch = 0; animation.bank = 0;
            flip = -360 * k;
        }
        animation.frame = new BodyPose(viewYaw, (90 + animation.pitch) * animation.amount * (1 - animation.stands) + flip,
                animation.bank * animation.amount * (1 - animation.stands) + roll, animation.amount * (1 - animation.stands));
        return animation.frame;
    }

    // Last, so a handler that hides or replaces this body has already spoken (see PoseBracket): what this borrows from
    // the player is given back at Post, and a cancelled render never reaches Post.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        BodyPose frame = frame(player, event.getPartialTick());
        if (frame == null) return;
        float bodyYaw = frame.bodyYaw();
        Borrowed held = BORROWED.get(player.getId());
        // A body copy draws this player again inside their own render: the outer render already turned them, and what
        // it borrowed must not be overwritten with the turned values.
        if (held == null || held.player != player) {
            held = new Borrowed(player);
            BORROWED.put(player.getId(), held);
            float viewPitch = player.getXRot();

            // Minecraft's upright player model faces the opposite direction once
            // it is pitched horizontal, so Flight uses the inverted yaw to keep
            // the head leading and the feet trailing behind.
            player.yBodyRot = bodyYaw;
            player.yBodyRotO = bodyYaw;

            // Keep the head aligned with the Flight body (centered with it, lifted a little so the player looks ahead
            // rather than along the body's flat axis). Without this, vanilla applies the look pitch a second time and
            // the head bends unnaturally when the player dives or climbs.
            player.setYHeadRot(bodyYaw);
            player.yHeadRotO = bodyYaw;
            float headPitch = Mth.lerp(frame.amount(), viewPitch, HEAD_LOOK_UP_DEGREES);
            player.setXRot(headPitch);
            player.xRotO = headPitch;

            // Stop vanilla's walk cycle for this render pass so the legs remain
            // straight instead of appearing to run while the player is flying.
            player.walkAnimation.setSpeed(0.0F);
            // speed(partialTick) interpolates from the previous speed. Updating
            // after setting zero clears that previous value too.
            player.walkAnimation.update(0.0F, 1.0F);
        }
        held.depth++;

        // PlayerRenderer applies body yaw after this event. The two yaw
        // rotations make the pitch relative to the direction the player faces,
        // rather than relative to the world's north/south axis.
        PoseBracket.open(event.getPoseStack(), player, PoseBracket.Kind.PLAYER);
        frame.apply(event.getPoseStack(), bodyYaw);
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER);
        Borrowed held = BORROWED.get(event.getEntity().getId());
        if (held == null || held.player != event.getEntity() || --held.depth > 0) return;
        BORROWED.remove(event.getEntity().getId());
        held.giveBack();
    }

    /**
     * A render cancelled after its Pre (by another mod's last-priority handler) never reaches Post: give the player back
     * their own yaw, look and stride before the next tick reads them, or a flyer's own camera would keep the head's pitch.
     */
    @SubscribeEvent
    public static void frameDrawn(RenderFrameEvent.Post event) {
        if (BORROWED.isEmpty()) return;
        for (Borrowed held : List.copyOf(BORROWED.values())) held.giveBack();
        BORROWED.clear();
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
        BORROWED.clear();
    }

    private static final class FlightAnimation {
        private double time;
        private float amount;
        private float pitch;
        private float bank;
        private float stands;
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

    /** A flyer's own body yaw, head and stride, kept while their render turns them; {@code depth} counts renders open. */
    private static final class Borrowed {
        private final Player player;
        private final float walkSpeed, bodyYaw, bodyYawO, headYaw, headYawO, pitch, pitchO;
        private int depth;

        private Borrowed(Player player) {
            this.player = player;
            walkSpeed = player.walkAnimation.speed();
            bodyYaw = player.yBodyRot;
            bodyYawO = player.yBodyRotO;
            headYaw = player.yHeadRot;
            headYawO = player.yHeadRotO;
            pitch = player.getXRot();
            pitchO = player.xRotO;
        }

        private void giveBack() {
            player.walkAnimation.setSpeed(walkSpeed);
            player.yBodyRot = bodyYaw;
            player.yBodyRotO = bodyYawO;
            player.setYHeadRot(headYaw);
            player.yHeadRotO = headYawO;
            player.setXRot(pitch);
            player.xRotO = pitchO;
        }
    }
}
