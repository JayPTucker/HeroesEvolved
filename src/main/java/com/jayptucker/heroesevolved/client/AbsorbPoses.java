package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.absorption.AbsorbMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Power Absorption's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person
 * ({@link #first}, from {@code FirstPersonArmGeometry}), in {@link RadiationPoses}' conventions: {@code main} reaches,
 * {@code off} is the other arm; {@code y = inward * k} turns the main arm across the body and {@code z = -inward * k} out
 * to its side (the other way round for {@code off}). One hand reaches and hooks; the other stays on the heart, where what
 * is taken arrives. The timing is {@link AbsorbMotion}'s, which bends the body under these arms.
 */
public final class AbsorbPoses {
    private AbsorbPoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case ABSORB_SENSE, ABSORB_DRAW, ABSORB_TAKE, ABSORB_GRIP, ABSORB_HURL, ABSORB_SHED, ABSORB_BREATH, ABSORB_PRESS,
                    ABSORB_AWAKEN -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY,
                             ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        switch (pose) {
            case ABSORB_SENSE -> {
                // A hand flat on the heart; the other open, low and a little out from the side, listening.
                float settle = move(age, 0, AbsorbMotion.SENSED, Ease.SMOOTH);
                set(off, -1.05F * settle, -inward * .62F * settle, .05F * inward);
                set(main, -.3F * settle + Mth.sin(ageInTicks * .12F) * .03F * settle, 0, -inward * .35F * settle);
            }
            case ABSORB_DRAW -> {
                // The lead arm locked out at their chest, shaking harder the longer it pulls; the other hand on the heart.
                float reach = move(age, 0, AbsorbMotion.REACHED, Ease.SMOOTH);
                float shake = Mth.sin(ageInTicks * 2.6F) * (.015F + .035F * Beats.between(age, AbsorbMotion.REACHED, 60)) * reach;
                set(main, Mth.lerp(reach, -.4F, aimX) + shake, Mth.lerp(reach, 0, aimY) + inward * shake, inward * .05F);
                set(off, -1.05F, -inward * .62F, .05F * inward);
            }
            case ABSORB_TAKE -> {
                // The reaching hand torn back to the chest; the other thrown back as the body rocks; then both settle.
                float torn = move(age, 0, AbsorbMotion.TORN, Ease.SNAP), settle = move(age, AbsorbMotion.SETTLING, AbsorbMotion.SETTLED, Ease.SMOOTH);
                set(main, Mth.lerp(settle, Mth.lerp(torn, aimX, -1.2F), -.15F), Mth.lerp(settle, Mth.lerp(torn, aimY, inward * .75F), 0), 0);
                set(off, Mth.lerp(settle, .35F * torn, 0), 0, Mth.lerp(settle, inward * .45F * torn, 0));
            }
            case ABSORB_GRIP -> {
                // Thrust out at the far foe; the fist closes and yanks down a little as the hand round its heart does.
                float thrust = move(age, 0, AbsorbMotion.THRUST, Ease.SNAP), close = move(age, AbsorbMotion.CLOSING, AbsorbMotion.CLOSED, Ease.SNAP);
                float settle = move(age, AbsorbMotion.CLOSED + 5, AbsorbMotion.CLOSED + 12, Ease.SMOOTH);
                set(main, Mth.lerp(settle, Mth.lerp(thrust, -.5F, aimX) + .14F * close, -.2F),
                        Mth.lerp(settle, aimY + inward * .1F * close, 0), -inward * .06F * close);
                set(off, -.45F + .25F * thrust, -inward * .15F, inward * .3F);
            }
            case ABSORB_HURL -> {
                // The power gathered under a palm at the heart, the other hand over it; then thrown palm first along the aim.
                float gather = move(age, 0, AbsorbMotion.GATHERED, Ease.SMOOTH), thrown = move(age, AbsorbMotion.GATHERED, AbsorbMotion.THROWN, Ease.SNAP);
                float settle = move(age, AbsorbMotion.THROWN + 5, AbsorbMotion.THROWN + 13, Ease.SMOOTH);
                set(main, Mth.lerp(settle, Mth.lerp(thrown, -1.1F * gather, aimX), -.15F),
                        Mth.lerp(settle, Mth.lerp(thrown, inward * .8F * gather, aimY), 0), 0);
                set(off, Mth.lerp(settle, Mth.lerp(thrown, -1.0F * gather, .3F), 0),
                        Mth.lerp(settle, -inward * .5F * gather * (1 - thrown), 0), Mth.lerp(settle, inward * .3F * thrown, 0));
            }
            case ABSORB_SHED -> {
                // Crossed tight over the chest, shaking, holding it in; then flung wide as it goes.
                float cross = move(age, 0, AbsorbMotion.CROSSED, Ease.SMOOTH), fling = move(age, AbsorbMotion.CROSSED, AbsorbMotion.FLUNG, Ease.SNAP);
                float settle = move(age, AbsorbMotion.FLUNG + 6, AbsorbMotion.FLUNG + 14, Ease.SMOOTH);
                float shake = Mth.sin(ageInTicks * 3.1F) * .04F * cross * (1 - fling), keep = 1 - settle;
                set(main, (Mth.lerp(fling, -1.3F * cross, -.5F) + shake) * keep, Mth.lerp(fling, inward * .9F * cross, 0) * keep, Mth.lerp(fling, 0, -inward * 1.6F) * keep);
                set(off, (Mth.lerp(fling, -1.3F * cross, -.5F) - shake) * keep, Mth.lerp(fling, -inward * .9F * cross, 0) * keep, Mth.lerp(fling, 0, inward * 1.6F) * keep);
            }
            case ABSORB_BREATH -> {
                // Arms opening low, palms up; when the breath arrives, both hands are brought in to the heart.
                float open = move(age, 0, AbsorbMotion.OPENED, Ease.SMOOTH), close = move(age, AbsorbMotion.BREATHED, AbsorbMotion.BREATHED + 3, Ease.SNAP);
                float keep = 1 - move(age, AbsorbMotion.BREATHED + 3, AbsorbMotion.BREATHED + 12, Ease.SMOOTH);
                set(main, Mth.lerp(close, -.6F * open, -.95F) * keep, Mth.lerp(close, -inward * .2F * open, inward * .5F) * keep, Mth.lerp(close, -inward * .6F * open, 0) * keep);
                set(off, Mth.lerp(close, -.6F * open, -.95F) * keep, Mth.lerp(close, inward * .2F * open, -inward * .5F) * keep, Mth.lerp(close, inward * .6F * open, 0) * keep);
            }
            case ABSORB_PRESS -> {
                // A palm driven flat along the aim onto their chest and held; the other hand drawn back at the hip.
                float thrust = move(age, 0, AbsorbMotion.PRESSED, Ease.SNAP), settle = move(age, AbsorbMotion.PRESSED + 8, AbsorbMotion.PRESSED + 16, Ease.SMOOTH);
                set(main, Mth.lerp(settle, Mth.lerp(thrust, -.4F, aimX + .05F), -.1F), Mth.lerp(settle, aimY * thrust, 0), 0);
                set(off, .25F * thrust * (1 - settle), 0, inward * .2F * thrust * (1 - settle));
            }
            case ABSORB_AWAKEN -> {
                // Clutching the heart, the other hand clawed low and shaking harder; then both thrown up and wide.
                float go = move(age, AbsorbMotion.AWAKENED, AbsorbMotion.AWAKENED + 3, Ease.SNAP);
                float shake = Mth.sin(ageInTicks * 2.6F) * .05F * Beats.between(age, 0, AbsorbMotion.AWAKENED) * (1 - go);
                set(main, Mth.lerp(go, -.55F, -2.3F) + shake, Mth.lerp(go, inward * .3F, 0), Mth.lerp(go, 0, -inward * .9F));
                set(off, Mth.lerp(go, -1.15F, -2.3F) - shake, Mth.lerp(go, -inward * .65F, 0), Mth.lerp(go, 0, inward * .9F));
            }
            default -> { }
        }
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        float spread = .4F, height = -.42F, depth = -.4F, pitch = -90, yaw = 0, roll = 0;
        switch (pose) {
            case ABSORB_SENSE -> {
                // The other hand on the heart at the bottom of the view; this one low and away.
                float settle = move(age, 0, AbsorbMotion.SENSED, Ease.SMOOTH);
                if (main) { spread = .6F; height = Mth.lerp(settle, -.5F, -.74F); pitch = -45; }
                else { spread = Mth.lerp(settle, .4F, .14F); height = -.62F; depth = -.32F; pitch = -70; roll = side * 20 * settle; }
            }
            case ABSORB_DRAW -> {
                float reach = move(age, 0, AbsorbMotion.REACHED, Ease.SMOOTH);
                float shake = Mth.sin(time * 2.6F) * (.004F + .01F * Beats.between(age, AbsorbMotion.REACHED, 60)) * reach;
                if (main) { spread = .26F; height = -.36F + shake; depth = Mth.lerp(reach, -.36F, -.6F); pitch = -94; yaw = 6; roll = -side * 12 * reach; }
                else { spread = .15F; height = -.62F; depth = -.32F; pitch = -70; roll = side * 20; }
            }
            case ABSORB_TAKE -> {
                float torn = move(age, 0, AbsorbMotion.TORN, Ease.SNAP), settle = move(age, AbsorbMotion.SETTLING, AbsorbMotion.SETTLED, Ease.SMOOTH);
                if (main) {
                    spread = Mth.lerp(torn, .26F, .12F); height = Mth.lerp(settle, Mth.lerp(torn, -.36F, -.62F), -.8F);
                    depth = Mth.lerp(torn, -.6F, -.3F); pitch = Mth.lerp(torn, -94, -62);
                } else { spread = .6F; height = -.85F; pitch = -40; }
            }
            case ABSORB_GRIP -> {
                float thrust = move(age, 0, AbsorbMotion.THRUST, Ease.SNAP), close = move(age, AbsorbMotion.CLOSING, AbsorbMotion.CLOSED, Ease.SNAP);
                float settle = move(age, AbsorbMotion.CLOSED + 5, AbsorbMotion.CLOSED + 12, Ease.SMOOTH);
                if (main) {
                    spread = .24F; height = -.34F - .05F * close - .3F * settle; depth = -.36F - .26F * thrust * (1 - settle);
                    pitch = -92 + 12 * close; roll = -side * 35 * close;
                } else { spread = .6F; height = -.74F; pitch = -50; }
            }
            case ABSORB_HURL -> {
                float gather = move(age, 0, AbsorbMotion.GATHERED, Ease.SMOOTH), thrown = move(age, AbsorbMotion.GATHERED, AbsorbMotion.THROWN, Ease.SNAP);
                if (main) {
                    spread = Mth.lerp(thrown, Mth.lerp(gather, .4F, .12F), .22F); height = Mth.lerp(thrown, Mth.lerp(gather, -.42F, -.6F), -.34F);
                    depth = Mth.lerp(thrown, -.32F, -.64F); pitch = Mth.lerp(thrown, -70, -95); roll = -side * 60 * thrown;
                } else {
                    spread = Mth.lerp(gather, .4F, .16F); height = Mth.lerp(thrown, Mth.lerp(gather, -.42F, -.64F), -.9F); depth = -.32F;
                    pitch = -70; roll = side * 25 * gather;
                }
            }
            case ABSORB_SHED -> {
                float cross = move(age, 0, AbsorbMotion.CROSSED, Ease.SMOOTH), fling = move(age, AbsorbMotion.CROSSED, AbsorbMotion.FLUNG, Ease.SNAP);
                float shake = Mth.sin(time * 3.1F) * .008F * cross * (1 - fling);
                spread = Mth.lerp(fling, Mth.lerp(cross, .4F, .1F), .75F); height = Mth.lerp(fling, -.42F - .13F * cross, -.3F) + shake;
                depth = Mth.lerp(fling, -.3F, -.38F); pitch = Mth.lerp(fling, -80, -110); yaw = -side * 30 * fling; roll = side * 40 * cross * (1 - fling);
            }
            case ABSORB_BREATH -> {
                float open = move(age, 0, AbsorbMotion.OPENED, Ease.SMOOTH), close = move(age, AbsorbMotion.BREATHED, AbsorbMotion.BREATHED + 3, Ease.SNAP);
                spread = Mth.lerp(close, .4F + .15F * open, .14F); height = Mth.lerp(close, -.42F - .2F * open, -.6F);
                depth = Mth.lerp(close, -.4F, -.3F); pitch = -70 - 20 * (1 - open); roll = -side * 60 * open * (1 - close);
            }
            case ABSORB_PRESS -> {
                float thrust = move(age, 0, AbsorbMotion.PRESSED, Ease.SNAP), settle = move(age, AbsorbMotion.PRESSED + 8, AbsorbMotion.PRESSED + 16, Ease.SMOOTH);
                if (main) { spread = .2F; height = -.36F - .4F * settle; depth = Mth.lerp(thrust, -.36F, -.62F); pitch = -96; roll = -side * 70 * thrust; }
                else { spread = .6F; height = -.85F; pitch = -40; }
            }
            case ABSORB_AWAKEN -> {
                float go = move(age, AbsorbMotion.AWAKENED, AbsorbMotion.AWAKENED + 3, Ease.SNAP);
                float shake = Mth.sin(time * 2.6F) * .012F * Beats.between(age, 0, AbsorbMotion.AWAKENED) * (1 - go);
                if (main) { spread = Mth.lerp(go, .3F, .7F); height = Mth.lerp(go, -.7F, -.15F) + shake; pitch = Mth.lerp(go, -60, -125); yaw = -side * 25 * go; }
                else { spread = Mth.lerp(go, .14F, .7F); height = Mth.lerp(go, -.62F, -.15F) - shake; depth = Mth.lerp(go, -.32F, -.4F);
                    pitch = Mth.lerp(go, -70, -125); yaw = -side * 25 * go; roll = side * 20 * (1 - go); }
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        if (roll != 0) stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static void set(ModelPart part, float x, float y, float z) {
        part.xRot = x;
        part.yRot = y;
        part.zRot = z;
    }
}
