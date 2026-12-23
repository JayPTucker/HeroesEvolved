package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.gifted.MobMoves;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;

/**
 * How a gifted monster holds its arms for a move, over whatever its own model does with them: both raised for a cast, one aimed
 * for a pointed move, both overhead for a slam; thrown through it as it is let go, and hanging when its power is off or it reels.
 * Illagers ({@code IllagerCastPoseMixin}) and the walking dead ({@code GiftedArmsMixin}) share these shapes. Every part turns
 * from where its own motion had it, so nothing jumps as a move begins and ends.
 */
public final class GiftedArms {
    private GiftedArms() {}

    /** A monster's body has just been posed: zombies and skeletons of every kind, and a witch, whose arms stay folded. */
    public static void after(LivingEntity mob, EntityModel<?> model, float partial) {
        if (!(mob instanceof Zombie || mob instanceof AbstractSkeleton || mob instanceof Witch)) return;
        ClientGifted.State state = ClientGifted.get(mob);
        if (state == null) return;
        float age = mob.tickCount + partial;
        if (model instanceof HumanoidModel<?> h) {
            pose(state, age, partial, h.head, h.rightArm, h.leftArm, h.rightLeg, h.leftLeg, () -> { });
            h.hat.copyFrom(h.head);
        } else if (model instanceof HierarchicalModel<?> w && state.casting()) {
            float k = gather(state.castProgress(0, partial));
            w.getAnyDescendantWithName("arms").ifPresent(arms -> { arms.xRot = Mth.lerp(k, arms.xRot, -2.1F + .05F * Mth.cos(age)); arms.y -= 1.5F * k; });
        }
    }

    /** {@code free}: called first if the arms are about to be used, for a body that keeps them folded. */
    public static void pose(ClientGifted.State state, float age, float partial, ModelPart head, ModelPart right, ModelPart left, ModelPart rightLeg, ModelPart leftLeg, Runnable free) {
        // Dampened or reeling: the power has gone out of it. Arms hang loose, head drops (the bosses skill's weak window
        // should read from across the room).
        if (state.dampened() || state.staggered() && !state.casting()) {
            free.run();
            float sway = Mth.cos(age * .12F) * .06F;
            set(right, .1F + sway, 0, .12F, 1);
            set(left, .1F - sway, 0, -.12F, 1);
            head.xRot = state.dampened() ? .35F : .55F;
            return;
        }
        if (state.casting()) {
            // Windup: the body gathers into the move over its first half and holds, trembling, until it lands.
            float k = state.castProgress(0, partial), ease = gather(k);
            MobMoves.Pose pose = pose(state.pose());
            if (pose != MobMoves.Pose.NONE) { free.run(); wind(pose, age, ease, k, head, right, left); }
            brace(ease * .3F, rightLeg, leftLeg);
            return;
        }
        // Release: the body snaps through the strike in four ticks and settles over ten (follow-through, then recovery).
        float since = state.sinceRelease(partial);
        if (since >= 14) return;
        MobMoves.Pose pose = pose(state.releasedPose());
        if (pose == MobMoves.Pose.NONE) return;
        free.run();
        float hit = since < 4 ? since / 4 : 1, settle = since < 4 ? 1 : 1 - (since - 4) / 10F;
        release(pose, hit, settle, head, right, left);
        brace(.35F * settle, rightLeg, leftLeg);
    }

    private static MobMoves.Pose pose(int ordinal) { return MobMoves.Pose.values()[Math.clamp(ordinal, 0, MobMoves.Pose.values().length - 1)]; }
    private static float gather(float k) { float g = Mth.clamp(k * 2, 0, 1); return g * g * (3 - 2 * g); }
    /** {@code part}, {@code k} of the way from where it is. */
    private static void set(ModelPart part, float x, float y, float z, float k) {
        part.xRot = Mth.lerp(k, part.xRot, x); part.yRot = Mth.lerp(k, part.yRot, y); part.zRot = Mth.lerp(k, part.zRot, z);
    }

    /** A windup's held shape, {@code ease} of the way in; it trembles harder as it nears landing ({@code k}). */
    private static void wind(MobMoves.Pose pose, float age, float ease, float k, ModelPart head, ModelPart right, ModelPart left) {
        float shake = Mth.cos(age * (.6662F + k * .6F)) * (.06F + .1F * k);
        switch (pose) {
            case CAST -> {
                set(right, shake, 0, Mth.PI * 3 / 4, ease);
                set(left, -shake, 0, -Mth.PI * 3 / 4, ease);
                head.xRot -= .25F * ease;
            }
            case POINT -> {
                set(right, -Mth.HALF_PI + head.xRot + shake * .3F, head.yRot, 0, ease);
                set(left, -.5F, .3F, 0, ease);
            }
            case SLAM -> {
                set(right, -Mth.PI * .92F + shake, -.15F, 0, ease);
                set(left, -Mth.PI * .92F + shake, .15F, 0, ease);
                head.xRot -= .35F * ease;
            }
            default -> { }
        }
    }

    /** The strike: arms thrown forward (a cast, a point) or down (a slam), then easing back. */
    private static void release(MobMoves.Pose pose, float hit, float settle, ModelPart head, ModelPart right, ModelPart left) {
        switch (pose) {
            case CAST, POINT -> {
                set(right, -Mth.HALF_PI * 1.05F * hit, -.1F, 0, settle);
                set(left, -Mth.HALF_PI * (pose == MobMoves.Pose.CAST ? 1.05F : .4F) * hit, .1F, 0, settle);
                head.xRot += .15F * hit * settle;
            }
            case SLAM -> {
                float arc = Mth.lerp(hit, -Mth.PI * .92F, -.25F);
                set(right, arc, 0, 0, settle);
                set(left, arc, 0, 0, settle);
                head.xRot += .4F * hit * settle;
            }
            default -> { }
        }
    }

    /** Feet planted apart for a big move. */
    private static void brace(float amount, ModelPart right, ModelPart left) {
        if (amount <= 0) return;
        right.xRot += amount; left.xRot -= amount * .6F;
        right.zRot += amount * .4F; left.zRot -= amount * .4F;
    }
}
