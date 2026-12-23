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
            case END_STAB, END_THROWN, END_WOUNDED, END_FLINCH, END_RESIST, END_SWEPT, END_RISE, END_RUSH, END_TEND, END_STEADY, END_STAND_BY -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY,
                             ModelPart main, ModelPart off, float inward) {
        limbs(model, pose, ClientArmPoseState.ageTicks(id), ageInTicks, main, off, inward);
    }

    /** The same at an {@code age} of the caller's own (tools/cut-stills.py draws these with no game running). */
    public static void limbs(PlayerModel<?> model, ArmPose pose, float age, float ageInTicks, ModelPart main, ModelPart off, float inward) {
        ModelPart mainLeg = main == model.rightArm ? model.rightLeg : model.leftLeg, offLeg = mainLeg == model.rightLeg ? model.leftLeg : model.rightLeg;
        switch (pose) {
            case END_STAB -> {
                // Both hands on the grip low at the hip; driven out in front at the belly, one fist behind the other; a
                // start as he takes hold of it; then both still on it, pushing, until it bursts. From the moment the
                // blade is drawn in him the fists are put exactly on it (BodyMotion.hold): these are where that leaves
                // them, near enough that nothing jumps as it takes over or lets go.
                float drive = move(age, 0, LastCutMotion.DRIVEN, Ease.DRIVE), strain = move(age, LastCutMotion.HEATING, LastCutMotion.STRAINING, Ease.SMOOTH);
                float start = Mth.sin(Beats.between(age, LastCutMotion.GRIPPED, LastCutMotion.GRIPPED + 5) * Mth.PI) * .12F;
                float push = .16F * strain + start;
                set(main, Mth.lerp(drive, -.3F, -.76F) + push, inward * Mth.lerp(drive, .45F, .23F), inward * (.75F + .12F * drive + .08F * strain));
                set(off, Mth.lerp(drive, 0, -.57F) + push, -inward * Mth.lerp(drive, 0, .48F), -inward * (.76F + .06F * drive + .06F * strain));
            }
            case END_THROWN -> {
                // Hit in the chest: the arms and legs left behind it, out toward him. Flung up over the head and wide as
                // they go over; the arms slapped out flat on the ground, dragging; then a hand to what is in the chest.
                float open = move(age, LastCutMotion.FOLDED, LastCutMotion.OPEN, Ease.SNAP), tuck = move(age, LastCutMotion.OVER - 2, LastCutMotion.LANDED, Ease.SMOOTH);
                float slap = move(age, LastCutMotion.LANDED, LastCutMotion.FLAT, Ease.DRIVE), trail = move(age, LastCutMotion.FLAT, LastCutMotion.STOPPED, Ease.SMOOTH);
                float look = move(age, LastCutMotion.LOOKS, LastCutMotion.LOOKING, Ease.SMOOTH);
                float flail = Mth.sin(age * 1.1F) * open * (1 - slap), bounce = Beats.jolt(age, LastCutMotion.FLAT, 6) * slap;
                float grope = Mth.sin(ageInTicks * .23F) * .06F * look, shake = Mth.sin(ageInTicks * 1.9F) * .025F * look;
                set(main, Mth.lerp(slap, Mth.lerp(open, -2.05F, -2.75F) + .22F * flail, -.05F - .25F * bounce),
                        0, -inward * (Mth.lerp(slap, .12F + .5F * open, 1.35F - .35F * trail) + grope));
                set(off, Mth.lerp(look, Mth.lerp(slap, Mth.lerp(open, -1.8F, -2.45F) - .25F * flail, -.05F - .35F * bounce), -.45F + shake),
                        -inward * .3F * look, inward * Mth.lerp(look, Mth.lerp(slap, .15F + .65F * open, 1.5F - .75F * trail), -.5F));
                float up = Mth.lerp(open, -1.05F, -.3F) - .35F * tuck;
                set(mainLeg, Mth.lerp(slap, up + .3F * flail, -.16F * bounce), 0, -inward * Mth.lerp(slap, .12F * open, .1F));
                set(offLeg, Mth.lerp(slap, up + .4F * open * (1 - tuck) - .3F * flail, -.26F * bounce), 0, inward * Mth.lerp(slap, .2F * open, .16F));
            }
            case END_RISE -> {
                // Off the ground on the hilt hand behind them, the other never leaving the chest; then as the wound has them.
                float prop = move(age, 1, LastCutMotion.SAT, Ease.SMOOTH), up = move(age, LastCutMotion.SAT + 4, LastCutMotion.KNELT, Ease.SMOOTH);
                float shake = Mth.sin(ageInTicks * 1.9F) * .025F;
                set(main, Mth.lerp(up, Mth.lerp(prop, -.05F, .5F), -.25F), 0, -inward * Mth.lerp(up, Mth.lerp(prop, 1.0F, .3F), .08F));
                set(off, Mth.lerp(prop, -.45F, -1.0F) + shake, -inward * Mth.lerp(prop, .3F, .8F), inward * Mth.lerp(prop, -.5F, .02F * up));
                set(mainLeg, 0, 0, -inward * .1F);
                set(offLeg, 0, 0, inward * .16F);
            }
            case END_RUSH -> {
                // Flat out: the legs reaching, one arm pumping, the other already out toward them.
                float swing = Mth.sin(age * Mth.TWO_PI / LastCutMotion.STRIDE);
                set(main, -.55F - 1.05F * swing, 0, -inward * .12F);
                set(off, -1.25F + .6F * swing, -inward * .1F, inward * .15F);
                set(mainLeg, 1.05F * swing, 0, 0);
                set(offLeg, -1.05F * swing, 0, 0);
            }
            case END_TEND -> {
                // The arms out as the knees hit; then both hands on them, one by the shards, pressing.
                float on = move(age, 2, LastCutMotion.HANDS, Ease.SMOOTH), press = Mth.sin(ageInTicks * .3F) * .05F * on;
                set(main, Mth.lerp(on, -.7F, -1.2F) + press, inward * .25F * on, -inward * .7F * (1 - on));
                set(off, Mth.lerp(on, -.5F, -1.4F) - press * .5F, -inward * .3F * on, inward * .9F * (1 - on));
            }
            case END_STEADY -> {
                // Both hands under them, heaving; then one at their back and one on their arm.
                float heave = move(age, 6, 20, Ease.SMOOTH), settle = move(age, 20, LastCutMotion.KNELT, Ease.SMOOTH);
                set(main, Mth.lerp(settle, Mth.lerp(heave, -1.1F, -1.5F), -1.3F), inward * Mth.lerp(settle, .25F, .1F), 0);
                set(off, Mth.lerp(settle, Mth.lerp(heave, -1.2F, -1.4F), -1.05F), -inward * Mth.lerp(settle, .3F, .45F), 0);
            }
            case END_STAND_BY -> {
                // A hand out to them as they pull up; then both on their own thighs, bent over to see.
                float bend = move(age, 6, 16, Ease.SMOOTH);
                set(main, Mth.lerp(bend, -.95F, -.72F), inward * .1F, -inward * .1F);
                set(off, Mth.lerp(bend, -.2F, -.72F), -inward * .1F * bend, inward * Mth.lerp(bend, .5F, .1F));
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
            case END_THROWN, END_RISE, END_SWEPT -> {
                // Thrown up and out at the edges of the view.
                spread = .7F; height = -.15F + Mth.sin(time * .9F) * .05F; pitch = -125; yaw = -side * 25;
            }
            case END_WOUNDED -> {
                if (main) { spread = .55F; height = -.8F; pitch = -40; }
                else { spread = .12F; height = -.64F; depth = -.3F; pitch = -70; roll = side * 25; }
            }
            case END_TEND, END_STEADY -> { spread = .22F; height = -.5F; depth = -.55F; pitch = -80; }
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
