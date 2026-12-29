package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A gesture's hands in first person, so they never pop: they come up into view as it begins, blend from one gesture to
 * the next, and drop away as it ends; vanilla's hand or item then comes up from below as it does when you switch items.
 * Where each gesture puts the hands is still {@link FirstPersonArmGeometry}.
 */
public final class HandMotion {
    /** Milliseconds (50 to a tick) to come up, to change gesture, and to drop away. */
    private static final int RAISE = 120, CHANGE = 90, LOWER = 150;
    /** Hands not drawn for this long start again from below. */
    private static final int AWAY = 120;
    /** Both hands' passes come in one frame; longer than this and the main hand's wasn't drawn at all. */
    private static final int FRAME = 50;
    /** A fist not drawn for this long isn't on screen (the view turned round, the screen hidden): several slow frames. */
    private static final int STALE = 400;

    /** What to draw this frame: the gesture, its age, and how far it has dropped away (0 to 1). */
    public record Shown(ArmPose pose, float age, float lowered) {}

    private static final class Hand {
        final Blend blend = new Blend();
        final Vector3f at = new Vector3f(), atLeft = new Vector3f();
        final Quaternionf turn = new Quaternionf(), turnLeft = new Quaternionf();
        /** The front of the fist as it was last drawn, in the hands' own view (70 degrees high, -z ahead), and when. */
        final Vector3f fist = new Vector3f();
        long fistAt = -1000;
    }

    private static Hand right = new Hand(), left = new Hand();
    private static ArmPose shown;
    private static float shownAge;
    private static long shownKey, drawnAt, framed, lowering = -1;

    private HandMotion() {}

    /** True for a gesture made by the main hand alone, which leaves the other hand to vanilla. None is now (TEMPLE, the
     *  last, became Shapeshifting's two-handed awakening); a new one-handed gesture is named here. */
    public static boolean oneHanded(ArmPose pose) { return false; }

    /**
     * Which hands to draw, or null for vanilla's. {@code pose} is the gesture to show now, or null for none; call it once
     * a frame, for the main hand.
     */
    public static Shown frame(AbstractClientPlayer player, ArmPose pose, boolean cutShort) {
        int id = player.getId();
        long now = ClientArmPoseState.now(id);
        framed = now;
        if (pose != null) {
            shown = pose;
            shownAge = ClientArmPoseState.ageTicks(id);
            // A held cast with no gesture of its own (an ice blast) still needs a key of its own.
            shownKey = ClientArmPoseState.key(id) * 1024 + pose.ordinal() + 1;
            drawnAt = now;
            lowering = -1;
            return new Shown(pose, shownAge, 0);
        }
        if (shown == null) return null;
        if (lowering < 0) lowering = now;
        float gone = (now - lowering) / (float) LOWER;
        // Nothing may hide a swing or an item in use, and hands that weren't on screen have nothing to drop.
        if (gone < 0 || gone >= 1 || cutShort || player.swinging || player.isUsingItem() || lowering - drawnAt > AWAY) {
            shown = null;
            lowering = -1;
            return null;
        }
        // Keeps vanilla's own hand below the view, so it comes up from there as ours has gone.
        var vanilla = Minecraft.getInstance().gameRenderer.itemInHandRenderer;
        // ...except a tool being coated, which is drawn where vanilla holds it and handed straight back.
        if (!ConjurePoses.holdsTool(shown)) vanilla.itemUsed(InteractionHand.MAIN_HAND);
        if (!oneHanded(shown)) vanilla.itemUsed(InteractionHand.OFF_HAND);
        return new Shown(shown, shownAge, gone);
    }

    /**
     * The gesture this frame drew, for the off hand's pass, or null. Vanilla leaves the main hand's pass out while the
     * off hand draws a bow, so it must never hide that hand for a gesture nobody drew.
     */
    public static ArmPose showing(AbstractClientPlayer player) {
        long since = ClientArmPoseState.now(player.getId()) - framed;
        return since >= 0 && since <= FRAME ? shown : null;
    }

    public static void clear() {
        shown = null;
        lowering = -1;
        right = new Hand();
        left = new Hand();
    }

    /** Puts an arm where the gesture wants it, blended from where it was. */
    public static void place(PoseStack stack, AbstractClientPlayer player, HumanoidArm arm, Shown frame, float clock) {
        long now = ClientArmPoseState.now(player.getId());
        Hand hand = arm == HumanoidArm.RIGHT ? right : left;
        boolean raised = hand.blend.seen() == 0 || now - hand.blend.seen() > AWAY || now < hand.blend.seen();
        if (raised) {
            hand = new Hand();
            if (arm == HumanoidArm.RIGHT) right = hand; else left = hand;
        }
        PoseStack own = new PoseStack();
        // The other way round: this hand does what the other one would, seen in a mirror.
        boolean mirrored = ClientArmPoseState.mirrored(player.getId());
        FirstPersonArmGeometry.pose(own, mirrored ? arm.getOpposite() : arm, frame.pose(), clock, frame.age());
        Matrix4f pose = own.last().pose();
        Vector3f at = pose.getTranslation(new Vector3f());
        Quaternionf turn = pose.getNormalizedRotation(new Quaternionf());
        if (mirrored) { at.x = -at.x; turn.set(turn.x, -turn.y, -turn.z, turn.w); }
        long began = Math.min(now, ClientArmPoseState.began(player.getId()));
        if (hand.blend.changes(shownKey, now, began, raised ? RAISE : CHANGE, false)) {
            if (raised) {
                hand.atLeft.set(0, -.55F, .12F);
                hand.turnLeft.identity();
            } else {
                hand.atLeft.set(hand.at).sub(at);
                hand.turnLeft.set(hand.turn).mul(new Quaternionf(turn).conjugate());
                if (hand.turnLeft.w < 0)
                    hand.turnLeft.set(-hand.turnLeft.x, -hand.turnLeft.y, -hand.turnLeft.z, -hand.turnLeft.w);
            }
        }
        float rest = hand.blend.left(now);
        at.fma(rest, hand.atLeft);
        turn = new Quaternionf().slerp(hand.turnLeft, rest).mul(turn);
        hand.at.set(at);
        hand.turn.set(turn);
        // Slow to leave, then quick: the end of the gesture is still seen.
        float down = .8F * frame.lowered() * frame.lowered();
        stack.translate(at.x, at.y - down, at.z);
        stack.mulPose(turn);
        turn.transform(hand.fist.set(arm == HumanoidArm.RIGHT ? -1 / 16F : 1 / 16F, 11 / 16F, 0)).add(at.x, at.y - down, at.z);
        hand.fistAt = System.currentTimeMillis();
    }

    /**
     * Where a gesture's hand was drawn in your own view a frame ago, so what leaves it can start there: in the hands' own
     * view, which is always 70 degrees high ({@code ConjureArt.view} puts it in the world). Null when no gesture has it up.
     */
    public static Vector3f fist(HumanoidArm arm) {
        Hand hand = arm == HumanoidArm.RIGHT ? right : left;
        return System.currentTimeMillis() - hand.fistAt > STALE || hand.fist.z > -.15F ? null : hand.fist;
    }
}
