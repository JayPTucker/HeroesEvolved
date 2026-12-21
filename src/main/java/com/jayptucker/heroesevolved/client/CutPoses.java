package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.LastCutMotion;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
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
 * The arms (and legs, off the ground) in Sylar's death, in third person ({@link #third}, from {@code PowerArmPoses})
 * and first person ({@link #first}, from {@code FirstPersonArmGeometry}), in {@link AbsorbPoses}' conventions:
 * {@code main} holds the sword, {@code off} is the other arm; {@code y = inward * k} turns the main arm across the body
 * and {@code z = -inward * k} out to its side (the other way round for {@code off}). The timing is
 * {@link LastCutMotion}'s, which bends the body under these arms.
 */
public final class CutPoses {
    private CutPoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case END_STAB, END_THROWN, END_WOUNDED, END_FLINCH, END_RESIST, END_SWEPT -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY,
                             ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        switch (pose) {
            case END_STAB -> {
                // Both hands on the grip low at the hip; driven out in front at the belly, one fist behind the other on
                // the grip (where LastCutArt draws it); a start as he takes hold of it; then both still on it, pushing,
                // shaking harder as it heats, until it bursts.
                float drive = move(age, 0, LastCutMotion.DRIVEN, Ease.DRIVE), strain = move(age, LastCutMotion.HEATING, LastCutMotion.STRAINING, Ease.SMOOTH);
                float start = Mth.sin(Beats.between(age, LastCutMotion.GRIPPED, LastCutMotion.GRIPPED + 5) * Mth.PI) * .12F;
                float shake = Mth.sin(ageInTicks * 2.7F) * .05F * Beats.between(age, LastCutMotion.HEATING, LastCutMotion.BURST);
                float x = Mth.lerp(drive, .15F, -1.05F) - .08F * strain + start + shake;
                set(main, x, inward * Mth.lerp(drive, .15F, .5F), -inward * .05F * (1 - drive));
                set(off, x + .1F - shake, -inward * Mth.lerp(drive, .75F, .56F), inward * .05F);
            }
            case END_THROWN -> {
                // Flung out wide off it, the legs thrown apart in the air; flat on the back with the arms out; then the
                // hilt hand low and the other pressed to the chest as they come up onto the knee.
                float down = move(age, LastCutMotion.LANDED - 2, LastCutMotion.LANDED, Ease.SNAP);
                float up = move(age, LastCutMotion.RISING, LastCutMotion.KNELT, Ease.SMOOTH);
                float fling = move(age, 0, 3, Ease.SNAP) * (1 - up);
                set(main, Mth.lerp(up, -2.3F * fling + .3F * down, -.25F), 0, Mth.lerp(up, -inward * (.9F + .3F * down) * fling, -inward * .08F));
                set(off, Mth.lerp(up, -2.1F * fling + .2F * down, -1.0F), Mth.lerp(up, 0, -inward * .8F), Mth.lerp(up, inward * (1.0F + .3F * down) * fling, 0));
                float air = 1 - down;
                set(model.rightLeg, (.45F + Mth.sin(ageInTicks * .9F) * .15F) * air * (1 - up), 0, .18F * air * (1 - up));
                set(model.leftLeg, (-.55F - Mth.sin(ageInTicks * .9F) * .15F) * air * (1 - up), 0, -.18F * air * (1 - up));
            }
            case END_WOUNDED -> {
                // A hand pressed to the shards in the chest, shaking a little; the hilt hanging low in the other.
                float shake = Mth.sin(ageInTicks * 1.9F) * .025F;
                set(main, -.25F + Mth.sin(ageInTicks * .17F) * .04F, 0, -inward * .08F);
                set(off, -1.0F + shake, -inward * .8F, inward * .02F);
            }
            case END_FLINCH -> {
                // An arm thrown up across the face, the other out behind for balance; then lowered a little.
                float up = move(age, 0, 2, Ease.SNAP), down = move(age, 10, 18, Ease.SMOOTH);
                set(main, -1.8F * up + .7F * down, inward * .85F * up * (1 - .4F * down), 0);
                set(off, .35F * up * (1 - down), 0, inward * .35F * up);
            }
            case END_RESIST -> {
                // Clawing ahead for anything to hold, the other forearm over the face against what flies past; each jolt
                // flings the reaching arm back.
                float jolt = age < LastCutMotion.BRACED ? 0
                        : Beats.jolt((age - LastCutMotion.BRACED) % HoleGeometry.JOLT_EVERY, 0, HoleGeometry.JOLT_EVERY * .8F);
                float brace = move(age, 0, LastCutMotion.BRACED, Ease.SNAP);
                float claw = Mth.sin(ageInTicks * .8F) * .2F;
                set(main, Mth.lerp(brace, -.4F, -1.65F) + claw + 1.1F * jolt, inward * .1F, -inward * (.15F + .3F * jolt));
                set(off, Mth.lerp(brace, -.4F, -1.8F) + .4F * jolt, -inward * .85F * brace, inward * .3F * jolt);
            }
            case END_SWEPT -> {
                // Off the feet and tumbling: everything thrown out, clutching at nothing.
                set(main, -2.2F + Mth.sin(ageInTicks * .9F) * .6F, 0, -inward * (1.1F + Mth.sin(ageInTicks * .7F) * .3F));
                set(off, -1.6F + Mth.sin(ageInTicks * .8F + 1) * .6F, 0, inward * (1.2F + Mth.sin(ageInTicks * .6F + 2) * .3F));
                set(model.rightLeg, Mth.sin(ageInTicks * .7F) * .7F, 0, .3F);
                set(model.leftLeg, -Mth.sin(ageInTicks * .7F) * .7F, 0, -.3F);
            }
            default -> { }
        }
    }

    /** In first person (the scene's film shows you from outside, so only a view left open sees these). */
    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        float spread = .4F, height = -.42F, depth = -.4F, pitch = -90, yaw = 0, roll = 0;
        switch (pose) {
            case END_STAB -> {
                // Both hands together low in the middle, driven ahead.
                float drive = move(age, 0, LastCutMotion.DRIVEN, Ease.DRIVE);
                spread = Mth.lerp(drive, main ? .3F : .2F, main ? .14F : .06F);
                height = -.5F + Mth.sin(time * 2.7F) * .01F * Beats.between(age, LastCutMotion.HEATING, LastCutMotion.BURST);
                depth = Mth.lerp(drive, -.34F, -.62F);
                pitch = -70;
            }
            case END_THROWN, END_SWEPT -> {
                // Thrown up and out at the edges of the view.
                spread = .7F; height = -.15F + Mth.sin(time * .9F) * .05F; pitch = -125; yaw = -side * 25;
            }
            case END_WOUNDED -> {
                if (main) { spread = .55F; height = -.8F; pitch = -40; }
                else { spread = .12F; height = -.64F; depth = -.3F; pitch = -70; roll = side * 25; }
            }
            case END_FLINCH -> {
                if (main) { spread = .1F; height = -.2F; depth = -.3F; pitch = -110; roll = side * 60; }
                else { spread = .6F; height = -.85F; pitch = -40; }
            }
            case END_RESIST -> {
                if (main) { spread = .3F; height = -.3F + Mth.sin(time * .8F) * .04F; depth = -.62F; pitch = -100; }
                else { spread = .1F; height = -.2F; depth = -.3F; pitch = -110; roll = side * 60; }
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
