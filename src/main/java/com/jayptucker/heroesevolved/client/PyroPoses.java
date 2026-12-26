package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.pyro.PyroMotion.*;

/**
 * Pyrokinesis's breath, in the arms: {@link com.jayptucker.heroesevolved.pyro.PyroMotion}'s beats, in third person ({@link #third})
 * and first ({@link #first}), in {@link AuroraPoses}' conventions. In, the elbows are drawn back and the hands close last; out,
 * an open palm; held, one fist shut at the ribs and the other hand flat over it like a lid. The older casts and the punches (FIRE_)
 * are in {@link PowerArmPoses} and {@link FirstPersonArmGeometry}.
 */
public final class PyroPoses {
    private PyroPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("PYRO_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            case PYRO_INHALE -> {
                // Reached out at the fire, then the elbows drawn all the way back past the ribs with it, the hands closing last.
                float draw = move(age, 0, FILLED, Ease.SMOOTH), strain = Mth.sin(time * 1.9F) * .02F * draw;
                set(main, Mth.lerp(draw, aimX + .1F, .62F) + strain, Mth.lerp(draw, aimY, in * .12F), -in * .34F * draw);
                set(off, Mth.lerp(draw, aimX + .1F, .62F) - strain, Mth.lerp(draw, aimY, -in * .12F), in * .34F * draw);
            }
            case PYRO_PUFF -> {
                // One open palm from the ribs along the breath, the other still shut at the side.
                float out = move(age, -.6F, BLOWN_OUT, Ease.SNAP), drop = move(age, 5, 12, Ease.SMOOTH);
                set(main, Mth.lerp(drop, Mth.lerp(out, .55F, aimX), -.2F), Mth.lerp(out, 0, aimY) * (1 - drop), 0);
                set(off, .5F * (1 - drop), -in * .15F, in * .22F * (1 - drop));
            }
            case PYRO_HOLD -> {
                // Very still: a fist at the ribs, the other hand flat above it, keeping the lid down.
                float shut = move(age, 0, 5, Ease.SMOOTH), press = Mth.sin(time * .5F) * .02F;
                set(main, -.62F * shut, in * .62F * shut, 0);
                set(off, (-.98F + press) * shut, -in * .78F * shut, 0);
            }
            case PYRO_SNUFF -> {
                // Pushed down into the ground with the flat of the hand, given a twist, and left there.
                float down = move(age, 0, SNUFFED, Ease.DRIVE), up = move(age, 10, 16, Ease.SMOOTH);
                set(main, Mth.lerp(up, Mth.lerp(down, -1.5F, -.62F), -.1F), in * .2F * Mth.sin(age * .9F) * down * (1 - up), 0);
                set(off, .3F * down * (1 - up), 0, in * .45F * down * (1 - up));
            }
            case PYRO_LID -> {
                // Both hands up and out over it, then pressed down together until it is shut.
                float up = move(age, 0, 3, Ease.SNAP), down = move(age, 3, LIDDED, Ease.DRIVE), rest = move(age, 12, 18, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(down, -2.35F * up, -.85F), -.1F);
                set(main, x, in * .22F * (1 - rest), -in * .3F * (1 - down));
                set(off, x, -in * .22F * (1 - rest), in * .3F * (1 - down));
            }
            case PYRO_WIDE -> {
                // Crossed at the chest with what they were all burning with, then thrown open: every one of them at once.
                float open = move(age, WIDE_HELD, WIDE_OPEN, Ease.SNAP), rest = move(age, WIDE_OPEN + 5, WIDE_OPEN + 11, Ease.SMOOTH), shake = Mth.sin(time * 2.4F) * .03F * (1 - open);
                set(main, Mth.lerp(rest, Mth.lerp(open, -1.15F, -1.45F), -.1F) + shake, Mth.lerp(open, in * .85F, -in * .2F) * (1 - rest), -in * 1.05F * open * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(open, -1.15F, -1.45F), -.1F) - shake, Mth.lerp(open, -in * .85F, in * .2F) * (1 - rest), in * 1.05F * open * (1 - rest));
            }
            case PYRO_SNATCH -> {
                // Out like catching a fly; shut; and hauled home to the hip.
                float out = move(age, -.6F, CAUGHT, Ease.SNAP), home = move(age, CAUGHT + 1, HOME, Ease.DRIVE), rest = move(age, 10, 14, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(out, -.3F, aimX), .5F) * (1 - .8F * rest), Mth.lerp(home, aimY * out, in * .1F), -in * .25F * home * (1 - rest));
                set(off, .35F * out * (1 - rest), 0, in * .5F * out * (1 - rest));
            }
            case PYRO_LOWRUN -> {
                // Skimming: palms down and back, the jets under them; the legs only touch now and then.
                float low = move(age, 0, 3, Ease.SNAP), skim = Mth.sin(time * .9F);
                set(main, 1.05F * low, 0, -in * .42F * low + skim * .03F);
                set(off, 1.05F * low, 0, in * .42F * low + skim * .03F);
                leg.xRot = Mth.lerp(low, leg.xRot, -.55F + .22F * skim);
                stand.xRot = Mth.lerp(low, stand.xRot, .85F + .16F * skim);
            }
            case PYRO_THROWN -> {
                // Knees up, arms in; uncurled at the top, one arm out, looking for the ground.
                float curl = move(age, -.6F, CURLED, Ease.SNAP) * (1 - move(age, UNCURLS, UNCURLED, Ease.SMOOTH)), out = move(age, UNCURLS, UNCURLED, Ease.SMOOTH);
                set(main, -1.05F * curl - .5F * out, in * .7F * curl, -in * .9F * out);
                set(off, -1.05F * curl - .35F * out, -in * .7F * curl, in * 1.15F * out);
                leg.xRot = -1.35F * curl - .25F * out;
                stand.xRot = -1.1F * curl + .3F * out;
                leg.yRot = stand.yRot = 0;
            }
            case PYRO_RUNAWAY -> {
                // The hands go to the ribs to keep it shut, and can't.
                float open = move(age, BURSTS, BURSTS + 2.5F, Ease.SNAP), shake = Mth.sin(age * 2.6F) * .05F * (1 - open), rest = move(age, 18, 26, Ease.SMOOTH);
                set(main, Mth.lerp(open, -.8F, .55F) * (1 - rest) + shake, in * .8F * (1 - open), -in * 1.1F * open * (1 - rest));
                set(off, Mth.lerp(open, -.8F, .55F) * (1 - rest) - shake, -in * .8F * (1 - open), in * 1.1F * open * (1 - rest));
            }
            case PYRO_PUFFED -> {
                // Hands on knees. The arms are straight; everything hangs off the shoulders.
                float bent = move(age, 0, BENT, Ease.SMOOTH), pant = wave(age, 13, .04F);
                set(main, (-.92F + pant) * bent, in * .04F * bent, -in * .1F * bent);
                set(off, (-.92F + pant) * bent, -in * .04F * bent, in * .1F * bent);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    // ---- First person

    /** Shut at the ribs, low and in; the flat hand over it; both on their knees, at the bottom of the view. */
    private static final FirstHand RIBS = new FirstHand(.3F, -.62F, -.42F, -84, 26, 0), LID = new FirstHand(.14F, -.4F, -.5F, -80, 52, 0),
            DOWN = new FirstHand(.32F, -.72F, -.5F, -52, 12, 0), BACK = new FirstHand(.62F, -.66F, -.3F, -50, -16, 0), KNEES = new FirstHand(.3F, -.66F, -.4F, -40, 8, 0);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        double hum = .005 * Math.sin(time * 1.7);
        return switch (pose) {
            case PYRO_INHALE -> FirstHand.AHEAD.by(.08, -.04, 0).to(RIBS.by(.18 + hum, .1 + hum, .06), move(age, 0, FILLED, Ease.SMOOTH));
            case PYRO_PUFF -> main ? RIBS.to(FirstHand.AHEAD, move(age, -.6F, BLOWN_OUT, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 12, Ease.SMOOTH)) : RIBS.to(FirstHand.LOW, move(age, 5, 12, Ease.SMOOTH));
            case PYRO_HOLD -> FirstHand.LOW.to((main ? RIBS : LID).by(0, hum, 0), move(age, 0, 5, Ease.SMOOTH));
            case PYRO_SNUFF -> main ? FirstHand.AHEAD.to(DOWN.by(0, 0, 0).turned(0, 10 * Math.sin(age * .9)), move(age, 0, SNUFFED, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 16, Ease.SMOOTH)) : FirstHand.LOW;
            case PYRO_LID -> FirstHand.LOW.to(FirstHand.RAISED.by(-.12, -.05, -.04), move(age, 0, 3, Ease.SNAP)).to(DOWN.by(.02, .06, 0), move(age, 3, LIDDED, Ease.DRIVE)).to(FirstHand.LOW, move(age, 12, 18, Ease.SMOOTH));
            case PYRO_WIDE -> FirstHand.CHEST.by(2 * hum, 2 * hum, 0).to(FirstHand.OPEN, move(age, WIDE_HELD, WIDE_OPEN, Ease.SNAP)).to(FirstHand.LOW, move(age, WIDE_OPEN + 5, WIDE_OPEN + 11, Ease.SMOOTH));
            case PYRO_SNATCH -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.03, .03, -.05), move(age, -.6F, CAUGHT, Ease.SNAP)).to(FirstHand.HIP, move(age, CAUGHT + 1, HOME, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 14, Ease.SMOOTH)) : FirstHand.LOW;
            case PYRO_LOWRUN -> FirstHand.LOW.to(BACK.by(hum, 2 * hum, 0), move(age, 0, 3, Ease.SNAP));
            case PYRO_THROWN -> FirstHand.LOW.to(FirstHand.CHEST, move(age, -.6F, CURLED, Ease.SNAP)).to(main ? FirstHand.LOW : FirstHand.WIDE, move(age, UNCURLS, UNCURLED, Ease.SMOOTH));
            case PYRO_RUNAWAY -> {
                double shake = .012 * Math.sin(age * 2.6);
                yield RIBS.by(shake, .06 + shake, 0).to(FirstHand.WIDE.by(-.08, .12, 0), move(age, BURSTS, BURSTS + 2.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 18, 26, Ease.SMOOTH));
            }
            case PYRO_PUFFED -> FirstHand.LOW.to(KNEES.by(0, .02 * Beats.wave(age, 13, 1), 0), move(age, 0, BENT, Ease.SMOOTH));
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static float wave(float age, float period, float size) { return (float) Beats.wave(age, period, size); }
    private static void set(ModelPart arm, float x, float y, float z) { arm.xRot = x; arm.yRot = y; arm.zRot = z; }
}
