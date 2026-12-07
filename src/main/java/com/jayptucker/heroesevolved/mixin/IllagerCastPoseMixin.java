package com.jayptucker.heroesevolved.mixin;

import com.jayptucker.heroesevolved.client.ClientGifted;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.AbstractIllager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A gifted illager winding up a move ({@code gifted/GiftedMob}) holds its arms the way the move will leave: both raised
 * like an evoker's spell for a cast, one aimed at its target for a pointed move, both overhead for a slam. Arms that
 * were crossed uncross. Everything else about the model is vanilla's.
 */
@Mixin(IllagerModel.class)
public abstract class IllagerCastPoseMixin {
    @Shadow @Final private ModelPart head;
    @Shadow @Final private ModelPart arms;
    @Shadow @Final private ModelPart rightArm;
    @Shadow @Final private ModelPart leftArm;

    @Shadow @Final private ModelPart leftLeg;
    @Shadow @Final private ModelPart rightLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/monster/AbstractIllager;FFFFF)V", at = @At("TAIL"))
    private void heroesevolved$castPose(AbstractIllager illager, float limbSwing, float limbSwingAmount, float age, float headYaw,
                                         float headPitch, CallbackInfo ci) {
        ClientGifted.State state = ClientGifted.get(illager);
        if (state == null) return;
        float partial = age - illager.tickCount;
        // Dampened or reeling: the power has gone out of it. Arms hang loose, head drops (the bosses skill's weak window
        // should read from across the room).
        if (state.dampened() || state.staggered() && !state.casting()) {
            loose(age, state.dampened() ? .35F : .55F);
            return;
        }
        if (state.casting()) {
            // Windup: the body gathers into the move over its first half and holds, trembling, until it lands.
            float k = state.castProgress(0, partial), gather = Mth.clamp(k * 2, 0, 1), ease = gather * gather * (3 - 2 * gather);
            pose(pose(state.pose()), age, ease, k);
            brace(ease * .3F);
            return;
        }
        // Release: the body snaps through the strike in four ticks and settles over ten (follow-through, then recovery).
        float since = state.sinceRelease(partial);
        if (since < 14) {
            MobMoves.Pose pose = pose(state.releasedPose());
            if (pose == MobMoves.Pose.NONE) return;
            float hit = since < 4 ? since / 4 : 1, settle = since < 4 ? 1 : 1 - (since - 4) / 10F;
            release(pose, hit, settle);
            brace(.35F * settle);
        }
    }

    private static MobMoves.Pose pose(int ordinal) {
        return MobMoves.Pose.values()[Math.clamp(ordinal, 0, MobMoves.Pose.values().length - 1)];
    }

    private void arms() {
        arms.visible = false;
        leftArm.visible = true;
        rightArm.visible = true;
        rightArm.z = 0; rightArm.x = -5; leftArm.z = 0; leftArm.x = 5;
    }

    /** A windup's held shape, eased in by {@code ease}; it trembles harder as it nears landing ({@code k}). */
    private void pose(MobMoves.Pose pose, float age, float ease, float k) {
        if (pose == MobMoves.Pose.NONE) return;
        arms();
        float shake = Mth.cos(age * (.6662F + k * .6F)) * (.06F + .1F * k);
        switch (pose) {
            case CAST -> {
                rightArm.xRot = shake * ease; leftArm.xRot = -shake * ease;
                rightArm.yRot = 0; leftArm.yRot = 0;
                rightArm.zRot = ease * (float) (Math.PI * 3 / 4); leftArm.zRot = -ease * (float) (Math.PI * 3 / 4);
                head.xRot -= .25F * ease;
            }
            case POINT -> {
                rightArm.xRot = Mth.lerp(ease, 0, -Mth.HALF_PI + head.xRot) + shake * .3F; rightArm.yRot = head.yRot * ease; rightArm.zRot = 0;
                leftArm.xRot = -.5F * ease; leftArm.yRot = .3F * ease; leftArm.zRot = 0;
            }
            case SLAM -> {
                rightArm.xRot = -Mth.PI * .92F * ease + shake; leftArm.xRot = -Mth.PI * .92F * ease + shake;
                rightArm.yRot = -.15F; leftArm.yRot = .15F;
                rightArm.zRot = 0; leftArm.zRot = 0;
                head.xRot -= .35F * ease;
            }
            default -> { }
        }
    }

    /** The strike: arms thrown forward (a cast, a point) or down (a slam), then easing back. */
    private void release(MobMoves.Pose pose, float hit, float settle) {
        arms();
        float out = hit * settle;
        switch (pose) {
            case CAST, POINT -> {
                rightArm.xRot = -Mth.HALF_PI * 1.05F * out; leftArm.xRot = -Mth.HALF_PI * (pose == MobMoves.Pose.CAST ? 1.05F : .4F) * out;
                rightArm.yRot = -.1F * out; leftArm.yRot = .1F * out;
                rightArm.zRot = 0; leftArm.zRot = 0;
                head.xRot += .15F * out;
            }
            case SLAM -> {
                float arc = Mth.lerp(hit, -Mth.PI * .92F, -.25F);
                rightArm.xRot = arc * settle; leftArm.xRot = arc * settle;
                rightArm.yRot = 0; leftArm.yRot = 0; rightArm.zRot = 0; leftArm.zRot = 0;
                head.xRot += .4F * out;
            }
            default -> { }
        }
    }

    /** Feet planted apart for a big move. */
    private void brace(float amount) {
        if (amount <= 0) return;
        rightLeg.xRot += amount; leftLeg.xRot -= amount * .6F;
        rightLeg.zRot += amount * .4F; leftLeg.zRot -= amount * .4F;
    }

    /** Spent of its power: arms hang at its sides, swaying; head bowed. */
    private void loose(float age, float droop) {
        arms();
        float sway = Mth.cos(age * .12F) * .06F;
        rightArm.xRot = .1F + sway; leftArm.xRot = .1F - sway;
        rightArm.yRot = 0; leftArm.yRot = 0;
        rightArm.zRot = .12F; leftArm.zRot = -.12F;
        head.xRot = droop;
    }
}
