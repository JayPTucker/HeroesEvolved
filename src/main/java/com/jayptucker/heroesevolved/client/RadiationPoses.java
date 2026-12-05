package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.radiation.RadMotion;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Induced Radioactivity's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person
 * ({@link #first}, from {@code FirstPersonArmGeometry}), in {@link KineticPoses}' conventions. A man who is a reactor:
 * the hands cup a core at the chest, palms thrust heat along the aim, the arms fling wide when the core lets go, a fist
 * takes hold of a collar, the core is raised overhead, two fingers send a lance. The timing is {@link RadMotion}'s, which
 * bends the body under these arms.
 */
public final class RadiationPoses {
    private RadiationPoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case RAD_CUP, RAD_PALMS, RAD_FLARE, RAD_GRIP, RAD_RAISE, RAD_POINT, RAD_LAUNCH, RAD_DIVE, RAD_AWAKEN -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY,
                             ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        float heat = Mth.sin(ageInTicks * 1.9F) * .02F;
        switch (pose) {
            case RAD_CUP -> {
                // Both palms cupped round the core in front of the chest, trembling as it swells.
                float close = move(age, 0, RadMotion.CUPPED, Ease.SMOOTH);
                set(model.rightArm, -1.15F + heat, Mth.lerp(close, -.2F, -.55F), .05F);
                set(model.leftArm, -1.15F - heat, Mth.lerp(close, .2F, .55F), -.05F);
            }
            case RAD_PALMS -> {
                // Both palms thrust out along the aim, heels together, holding the heat on the target.
                float drive = move(age, 0, RadMotion.DRIVEN, Ease.SNAP);
                set(model.rightArm, Mth.lerp(drive, -1.0F, aimX) + heat, aimY - .2F, .04F);
                set(model.leftArm, Mth.lerp(drive, -1.0F, aimX) - heat, aimY + .2F, -.04F);
            }
            case RAD_FLARE -> {
                // The arms flung wide and up, chest thrown out: the core letting go; then they drop, spent.
                float fling = move(age, 0, RadMotion.FLUNG, Ease.SNAP) - .45F * move(age, RadMotion.OPEN, RadMotion.SPENT, Ease.SMOOTH);
                set(model.rightArm, Mth.lerp(fling, -.6F, -.45F), 0, Mth.lerp(fling, .3F, 1.55F) + heat);
                set(model.leftArm, Mth.lerp(fling, -.6F, -.45F), 0, -Mth.lerp(fling, .3F, 1.55F) - heat);
            }
            case RAD_GRIP -> {
                // One fist takes hold of the foe's collar at arm's length; the other drawn back at the ribs.
                float reach = move(age, 0, RadMotion.GRIPPED, Ease.SNAP);
                set(main, Mth.lerp(reach, -.5F, aimX + .1F) + heat, aimY + inward * .05F, -.08F * inward);
                set(off, -.55F, -inward * .1F, inward * .32F);
            }
            case RAD_RAISE -> {
                // The core raised overhead in both hands.
                float lift = move(age, 0, RadMotion.RAISED, Ease.SMOOTH);
                // Apart above the head, so the core sits over it and the fists never cross the face.
                set(model.rightArm, Mth.lerp(lift, -1.1F, -3.15F) + heat, -.1F, Mth.lerp(lift, .2F, .4F));
                set(model.leftArm, Mth.lerp(lift, -1.1F, -3.15F) - heat, .1F, -Mth.lerp(lift, .2F, .4F));
            }
            case RAD_POINT -> {
                // Two fingers flicked straight at the target; the other hand low.
                float flick = Mth.sin(Beats.between(age, 0, RadMotion.FLICKED) * Mth.PI) * .18F;
                set(main, aimX - flick, aimY, -.05F * inward);
                set(off, .2F, -inward * .4F, inward * .5F);
            }
            case RAD_LAUNCH -> {
                // Palms driven down at the blast, then flung down and back behind as it throws the body up.
                float out = move(age, 0, RadMotion.LAUNCHED, Ease.SNAP);
                set(model.rightArm, Mth.lerp(out, -.5F, .55F), 0, Mth.lerp(out, .15F, .35F));
                set(model.leftArm, Mth.lerp(out, -.5F, .55F), 0, -Mth.lerp(out, .15F, .35F));
            }
            case RAD_DIVE -> {
                // Both fists driven down ahead along the dive, close together.
                float down = move(age, 0, RadMotion.DIVING, Ease.SNAP);
                set(model.rightArm, Mth.lerp(down, -2.6F, -1.0F) + heat, -.2F, .05F);
                set(model.leftArm, Mth.lerp(down, -2.6F, -1.0F) - heat, .2F, -.05F);
            }
            case RAD_AWAKEN -> {
                // Hands clenched tight at the belly round a core that will not stop, shaking harder; flung wide and
                // up as it breaks out.
                float shake = Mth.sin(ageInTicks * 2.4F) * .05F * Beats.between(age, 0, RadMotion.BREAKING);
                float open = move(age, RadMotion.BREAKING, RadMotion.AWAKENED, Ease.SNAP);
                // Wide is a side swing with the arm low (Flare's way): a side swing on an arm already forward barely moves it.
                set(model.rightArm, Mth.lerp(open, -.75F, -.5F) + shake, Mth.lerp(open, -.6F, 0), Mth.lerp(open, .05F, 1.95F));
                set(model.leftArm, Mth.lerp(open, -.75F, -.5F) - shake, Mth.lerp(open, .6F, 0), -Mth.lerp(open, .05F, 1.95F));
            }
            default -> { }
        }
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        float spread = .4F, height = -.42F, depth = -.4F, pitch = -90, yaw = 0, roll = 0;
        float heat = Mth.sin(time * 1.9F) * .005F;
        switch (pose) {
            case RAD_CUP -> {
                float close = move(age, 0, RadMotion.CUPPED, Ease.SMOOTH);
                spread = Mth.lerp(close, .34F, .2F); height = -.42F + heat; depth = -.42F; pitch = -95; yaw = -10 * close; roll = side * 30 * close;
            }
            case RAD_PALMS -> {
                float drive = move(age, 0, RadMotion.DRIVEN, Ease.SNAP);
                spread = .22F; height = -.36F + heat; depth = -.3F - .24F * drive; pitch = -92; roll = -side * 70;
            }
            case RAD_FLARE -> {
                float fling = move(age, 0, RadMotion.FLUNG, Ease.SNAP) - .45F * move(age, RadMotion.OPEN, RadMotion.SPENT, Ease.SMOOTH);
                spread = .45F + .2F * fling; height = -.45F + .1F * fling; depth = -.38F; pitch = -80 - 30 * fling; yaw = -side * 25 * fling;
            }
            case RAD_GRIP -> {
                float reach = move(age, 0, RadMotion.GRIPPED, Ease.SNAP);
                if (main) { spread = .28F; height = -.4F; depth = -.32F - .26F * reach; pitch = -92; yaw = 8; }
                else { spread = .6F; height = -.7F; pitch = -50; }
            }
            case RAD_RAISE -> {
                float lift = move(age, 0, RadMotion.RAISED, Ease.SMOOTH);
                spread = Mth.lerp(lift, .3F, .5F); height = Mth.lerp(lift, -.45F, .26F) + heat; depth = -.4F; pitch = Mth.lerp(lift, -95, -168);
            }
            case RAD_POINT -> {
                float flick = Mth.sin(Beats.between(age, 0, RadMotion.FLICKED) * Mth.PI);
                if (main) { spread = .28F; height = -.36F; depth = -.5F - .05F * flick; pitch = -92 + 8 * flick; yaw = 6; }
                else { spread = .56F; height = -.62F; pitch = -50; }
            }
            case RAD_LAUNCH -> {
                // Palms down at the blast, then gone down out of sight as the body is thrown up.
                float out = move(age, 0, RadMotion.LAUNCHED, Ease.SNAP);
                spread = .4F; height = -.5F - .35F * out; depth = -.36F; pitch = -130 - 30 * out;
            }
            case RAD_DIVE -> {
                // Both fists ahead and low along the dive.
                float down = move(age, 0, RadMotion.DIVING, Ease.SNAP);
                spread = Mth.lerp(down, .34F, .18F); height = -.38F + heat; depth = -.48F; pitch = -100 - 20 * down;
            }
            case RAD_AWAKEN -> {
                // Clenched low at the belly, shaking harder; flung out past the top corners as it breaks out.
                float shake = Mth.sin(time * 2.4F) * .012F * Beats.between(age, 0, RadMotion.BREAKING);
                float open = move(age, RadMotion.BREAKING, RadMotion.AWAKENED, Ease.SNAP);
                spread = Mth.lerp(open, .24F, .7F) + shake; height = Mth.lerp(open, -.62F, -.2F) + shake;
                depth = -.38F; pitch = Mth.lerp(open, -70, -120); yaw = -side * 25 * open;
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
