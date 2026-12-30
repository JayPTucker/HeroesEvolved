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

import static com.jayptucker.heroesevolved.cryo.CryoMotion.*;

/**
 * The arms of a cryokinetic's four newer gestures ({@code cryo/CryoMotion} has the body and the beats), in third person and first: the
 * breath, the crack, the turn and the toe-pick. All four are quick and then dead still; nothing drifts, and only the one hand works.
 * Their older gestures are in {@link PowerArmPoses} and {@link FirstPersonArmGeometry}.
 */
public final class CryoPoses {
    private CryoPoses() {}

    public static boolean owns(ArmPose pose) { return pose == ArmPose.CRYO_BREATH || pose == ArmPose.CRYO_CRACK || pose == ArmPose.CRYO_TURN || pose == ArmPose.CRYO_TOEPICK; }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            case CRYO_BREATH -> {
                // Two fingers, straight out from under the chin; the other hand is behind them, down and open.
                float out = move(age, -.5F, POINTED, Ease.SNAP), rest = move(age, BREATHED, BREATH_DONE, Ease.SMOOTH);
                arm(main, in, l(rest, l(out, -1.9F, aimX), -.1F), l(out, .55F, aimY) * (1 - rest), 0);
                arm(off, -in, l(rest, .55F * out, -.1F), 0, .35F * out * (1 - rest));
            }
            case CRYO_CRACK -> {
                // Drawn back no further than the ear; one knuckle; and back.
                float back = move(age, 0, COCKED, Ease.SMOOTH), knock = move(age, COCKED, KNOCKED, Ease.SNAP), rest = move(age, KNOCKED + 2, CRACK_DONE, Ease.SMOOTH);
                arm(main, in, l(rest, l(knock, -1.75F * back, aimX + .08F), -.1F), l(knock, -.25F * back, aimY + .08F) * (1 - rest), 0);
                arm(off, -in, l(rest, -.45F * back, -.1F), .55F * back * (1 - rest), 0);
            }
            case CRYO_TURN -> {
                // Both hands flat on it, and round: the arms stay where they are, and the body does it.
                float on = move(age, -.5F, 1.5F, Ease.SNAP), round = move(age, 1.5F, SWUNG, Ease.DRIVE), rest = move(age, SWUNG + 4, TURN_DONE, Ease.SMOOTH);
                arm(main, in, l(rest, -1.4F * on, -.1F), l(round, -.35F, .5F) * on * (1 - rest), 0);
                arm(off, -in, l(rest, -1.3F * on, -.1F), l(round, .5F, -.35F) * on * (1 - rest), 0);
            }
            case CRYO_TOEPICK -> {
                // One palm straight out, the other arm thrown back, one toe down behind.
                float stop = move(age, -.5F, STOPPED, Ease.SNAP), rest = move(age, STANDS, TOE_DONE, Ease.SMOOTH);
                arm(main, in, l(rest, l(stop, .4F, aimX), -.1F), aimY * stop * (1 - rest), 0);
                arm(off, -in, l(rest, .85F * stop, -.1F), 0, .75F * stop * (1 - rest));
                float k = stop * (1 - rest);
                leg.xRot = l(k, leg.xRot, .72F); stand.xRot = l(k, stand.xRot, -.12F);
                leg.yRot = stand.yRot = 0;
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
    private static void arm(ModelPart arm, float in, float x, float across, float out) { arm.xRot = x; arm.yRot = in * across; arm.zRot = -in * out; }

    // ---- First person

    /** By the cheek; flat against something in front; low and behind. */
    private static final FirstHand CHEEK = new FirstHand(.42F, -.24F, -.34F, -96, 8, 30), FLAT = new FirstHand(.3F, -.34F, -.6F, -96, -8, 70);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        FirstHand low = FirstHand.LOW, ahead = FirstHand.AHEAD;
        (switch (pose) {
            case CRYO_BREATH -> main ? CHEEK.to(ahead, move(age, -.5F, POINTED, Ease.SNAP)).to(low, move(age, BREATHED, BREATH_DONE, Ease.SMOOTH)) : low;
            case CRYO_CRACK -> main ? low.to(CHEEK, move(age, 0, COCKED, Ease.SMOOTH)).to(ahead.by(-.08, .02, .02), move(age, COCKED, KNOCKED, Ease.SNAP)).to(low, move(age, KNOCKED + 2, CRACK_DONE, Ease.SMOOTH)) : low;
            case CRYO_TURN -> low.to(FLAT, move(age, -.5F, 1.5F, Ease.SNAP)).to(FLAT.by(main ? -.26 : .26, .02, main ? -.08 : .1), move(age, 1.5F, SWUNG, Ease.DRIVE)).to(low, move(age, SWUNG + 4, TURN_DONE, Ease.SMOOTH));
            case CRYO_TOEPICK -> main ? low.to(ahead.by(-.1, .06, -.04).turned(-20, 0), move(age, -.5F, STOPPED, Ease.SNAP)).to(low, move(age, STANDS, TOE_DONE, Ease.SMOOTH)) : low;
            default -> low;
        }).apply(stack, side);
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static float l(float k, float a, float b) { return Mth.lerp(k, a, b); }
}
