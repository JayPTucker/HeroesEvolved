package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.ArmScores.Hands;
import com.jayptucker.heroesevolved.client.ArmScores.Score;
import com.jayptucker.heroesevolved.client.ArmScores.Arms;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;
import static com.jayptucker.heroesevolved.client.ArmScores.*;

/**
 * The arms and legs of a flyer's newer gestures ({@code flight/FlightMotion} has the body and the beats), in third person and first.
 * Every one is about what the air is doing: arms in goes faster, arms out stops, and nothing is ever pushed at anybody. In Talon it's the
 * feet that do the work and the arms that balance it. Their older gestures are in {@link PowerArmPoses} and {@link FirstPersonArmGeometry}.
 */
public final class FlightPoses {
    private FlightPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    private static final Arms EASY = both(-.04, 0, .08);
    /** Back along the body, palms in. */
    private static final Arms SWEPT = both(.34, 0, .1);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, WIDE = FirstHand.WIDE, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED;
    /** Flat against the air in front, fingers up. */
    private static final FirstHand PALM = AHEAD.by(.04, .05, -.02).turned(-20, 0);
    /** Out to the side of the view, a wing of a hand. */
    private static final FirstHand WING = OPEN.by(.26, .02, 0).turned(10, -18);
    /** On the ground in front of them. */
    private static final FirstHand DOWN = AHEAD.by(.02, -.24, .06).turned(28, 0);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        score(FLIGHT_STALL, 0).arms(0, both(-.6, -.2, .4), null).arms(3, both(-1.9, -.7, .5), Ease.SNAP).arms(12, both(-1.2, -.6, .9), Ease.SMOOTH).arms(20, both(-.3, 0, .4), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, WING.by(0, .2, 0), WING.by(0, .16, 0), Ease.SNAP).hands(12, WIDE.by(0, .1, 0), WIDE.by(0, .06, 0), Ease.SMOOTH).hands(20, LOW, LOW, Ease.SMOOTH);
        score(FLIGHT_OUT, 0).arms(0, both(-.3, 0, .4), null).arms(6, arms(-1.1, -.3, 1.1, -.8, -.2, 1.3), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(6, WIDE.by(0, .05, 0), GONE.by(.05, -.25, 0), Ease.SMOOTH);
        score(FLIGHT_CLIMB, 0).arms(0, arms(-1.0, 0, .1, .1, 0, .1), null).arms(4, arms(-3.05, 0, .04, .22, 0, .12), Ease.SNAP).arms(14, arms(-3.0, 0, .06, .26, 0, .1), Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(4, RAISED.by(-.04, .1, 0), GONE, Ease.SNAP);
        score(FLIGHT_FOLD, 0).arms(0, both(-.4, 0, .5), null).arms(4, both(.12, .06, -.02), Ease.SNAP).hands(0, WING, WING, null).hands(4, LOW.by(-.02, -.12, .04), LOW.by(-.02, -.12, .04), Ease.SNAP);
        score(FLIGHT_HANG, 0).arms(0, both(-.4, 0, .5), null).arms(6, arms(-.1, .1, .1, -.16, 0, .22), Ease.SMOOTH).hands(0, WING, WING, null).hands(6, LOW, LOW.by(0, -.06, 0), Ease.SMOOTH);
        score(FLIGHT_LAUNCH, .3).arms(0, arms(.7, 0, .1, -.9, 0, .1), null).arms(3, arms(-2.5, 0, .08, .5, 0, .16), Ease.SNAP).arms(12, SWEPT, Ease.SMOOTH)
                .hands(0, GONE, CHEST, null).hands(3, AHEAD.by(.02, .12, -.1), GONE, Ease.SNAP).hands(12, LOW, GONE, Ease.SMOOTH);
        // Up, and down once, hard.
        score(FLIGHT_BEAT, 0).arms(0, both(-2.6, 0, -.5), null).arms(3, both(-.3, .1, .24), Ease.DRIVE).arms(7, both(.1, 0, .6), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(.14, .1, 0), RAISED.by(.14, .1, 0), null).hands(3, DOWN.by(.16, 0, 0), DOWN.by(.16, 0, 0), Ease.DRIVE).hands(7, LOW, LOW, Ease.SMOOTH);
        score(FLIGHT_PULL, .4).arms(0, both(.1, 0, 0), null).arms(3, arms(-1.4, .9, 0, -1.2, .95, 0), Ease.SNAP).arms(8, both(-1.0, .8, .2), Ease.SMOOTH).arms(14, SWEPT, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, WING, WING.by(0, -.04, 0), Ease.SNAP).hands(8, WING.by(.03, -.06, 0), WING.by(.03, -.08, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Both palms, one a bit behind the other.
        score(FLIGHT_BRAKE, .6).arms(0, both(.3, 0, .1), null).arms(2.5, arms(-1.62, .06, 0, -1.4, .3, 0), Ease.SNAP).arms(9, arms(-1.55, .06, 0, -1.3, .3, 0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2.5, PALM, PALM.by(.04, -.06, .08), Ease.SNAP).hands(9, PALM.by(0, -.01, .04), PALM.by(.04, -.07, .1), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // A fist into the floor, the other arm out to the side to stay up on.
        score(FLIGHT_SPEND, 0).arms(0, arms(-2.6, .1, 0, -.2, 0, .7), null).arms(1.5, arms(-.7, .25, 0, -.35, 0, 1.15), Ease.DRIVE).arms(7, arms(-.72, .22, 0, -.4, 0, .95), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, RAISED, GONE, null).hands(1.5, DOWN.by(-.14, .02, -.06), GONE, Ease.DRIVE).hands(7, DOWN.by(-.14, .03, -.05), GONE, Ease.SMOOTH).hands(14, LOW, GONE, Ease.SMOOTH);
        score(FLIGHT_SKIM, 0).arms(0, both(-.6, 0, .3), null).arms(2, arms(-2.5, -.2, .1, -.35, .2, .5), Ease.SNAP).arms(8, arms(-2.45, -.2, .1, -.3, .2, .5), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, AHEAD.by(-.02, .04, -.14), DOWN.by(.16, -.02, .02), Ease.SNAP).hands(8, AHEAD.by(-.02, .02, -.12), DOWN.by(.16, -.03, .03), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(FLIGHT_FLIP, 0).arms(0, both(-2.7, 0, .2), null).arms(6, both(-1.1, .5, 0), Ease.SMOOTH).arms(14, both(-1.1, .5, 0), Ease.SMOOTH).arms(20, SWEPT, Ease.SNAP)
                .hands(0, RAISED, RAISED, null).hands(6, CHEST, CHEST, Ease.SMOOTH).hands(14, CHEST, CHEST, null).hands(20, WING, WING, Ease.SNAP);
        // The inside arm drops, the outside one goes up over it: a wing going over.
        score(FLIGHT_TURN, 0).arms(0, both(-.7, .3, .3), null).arms(4, arms(-.9, 1.1, .2, -2.2, .9, 0), Ease.DRIVE).arms(10, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, WING.by(.02, -.12, 0), WING.by(-.02, .16, 0), Ease.DRIVE).hands(10, LOW, LOW, Ease.SMOOTH);
        // Talon: they're for balance.
        score(FLIGHT_HEEL, 0).arms(0, both(-1.1, -.5, .2), null).arms(1.5, both(-.5, -.2, 1.0), Ease.DRIVE).arms(5, both(-.8, -.2, .8), Ease.SMOOTH).arms(10, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(1.5, WING.by(0, -.06, 0), WING.by(0, -.02, 0), Ease.DRIVE).hands(5, WING.by(.03, -.08, 0), WING.by(.03, -.05, 0), Ease.SMOOTH).hands(10, LOW, LOW, Ease.SMOOTH);
        score(FLIGHT_RAKE, 0).arms(0, arms(-1.2, .7, 0, -.6, 0, .4), null).arms(1.5, arms(-1.3, -1.0, .1, -1.0, .7, 0), Ease.DRIVE).arms(5, arms(-1.0, -.8, .3, -.8, .4, .1), Ease.SMOOTH).arms(11, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(1.5, WING, CHEST.by(-.06, .06, -.04), Ease.DRIVE).hands(5, WING.by(.05, -.06, 0), CHEST.by(0, -.04, 0), Ease.SMOOTH).hands(11, LOW, LOW, Ease.SMOOTH);
        score(FLIGHT_STOOP, 0).arms(0, both(-1.0, -.2, .3), null).arms(3.5, both(.3, .1, 0), Ease.SNAP).arms(6, both(-2.6, 0, .5), Ease.DRIVE).arms(9, both(-1.1, -.3, .7), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3.5, LOW, LOW, Ease.SNAP).hands(6, RAISED.by(.16, .06, 0), RAISED.by(.16, .06, 0), Ease.DRIVE).hands(9, WING, WING, Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, in, work(pose, age, time));
        legs(model, pose, age, time, main == model.rightArm);
    }
    /** Held poses: how they go on moving. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case FLIGHT_STALL -> .3F * (float) Beats.wave(age, 5, 1);
            case FLIGHT_OUT -> .12F * (float) Beats.wave(age, 17, 1);
            // Everything shakes, tucked in at that speed.
            case FLIGHT_FOLD -> .02F * Mth.sin(time * 3.1F);
            case FLIGHT_CLIMB -> .02F * Mth.sin(time * 1.3F);
            default -> .012F * Mth.sin(time * .2F);
        };
    }
    /** In the air the legs trail; here they do the talking. */
    private static void legs(PlayerModel<?> model, ArmPose pose, float age, float time, boolean right) {
        ModelPart lead = right ? model.rightLeg : model.leftLeg, rear = right ? model.leftLeg : model.rightLeg;
        float in = right ? 1 : -1;
        switch (pose) {
            case FLIGHT_HEEL -> kick(lead, rear, 0, Beats.move(age, -.5F, 1.5F, Ease.DRIVE), Beats.move(age, 5, 10, Ease.SMOOTH), -2.0F, -1.15F, 0);
            case FLIGHT_RAKE -> kick(rear, lead, 0, Beats.move(age, -.5F, 1.5F, Ease.DRIVE), Beats.move(age, 5, 11, Ease.SMOOTH), -1.5F, -1.5F, .9F * in);
            case FLIGHT_STOOP -> {
                float up = Beats.move(age, 0, 3.5F, Ease.SNAP), down = Beats.move(age, 3.5F, 6, Ease.DRIVE), rest = Beats.move(age, 7, 14, Ease.SMOOTH);
                lead.xRot = Mth.lerp(rest, Mth.lerp(down, -1.5F * up, -.55F), 0); rear.xRot = Mth.lerp(rest, Mth.lerp(down, -1.3F * up, -.45F), 0);
            }
            case FLIGHT_BRAKE -> { float k = Beats.move(age, 0, 2.5F, Ease.SNAP) * (1 - Beats.move(age, 9, 14, Ease.SMOOTH)); lead.xRot = -.8F * k; rear.xRot = -.35F * k; }
            case FLIGHT_BEAT -> { float k = Beats.move(age, 0, 3, Ease.DRIVE) * (1 - Beats.move(age, 6, 12, Ease.SMOOTH)); lead.xRot = -.7F * k; rear.xRot = -.5F * k; }
            case FLIGHT_FLIP -> { float k = (float) Math.sin(Math.PI * Beats.between(age, 0, com.jayptucker.heroesevolved.flight.FlightMotion.FLIPPED)); lead.xRot = -1.7F * k; rear.xRot = -1.55F * k; }
            // One foot crossed on the other: standing on nothing.
            case FLIGHT_HANG -> { lead.xRot = -.12F; lead.zRot = .06F * in; rear.xRot = .16F + .03F * Mth.sin(time * .08F); rear.zRot = -.04F * in; }
            case FLIGHT_CLIMB -> { lead.xRot = .08F; rear.xRot = -.32F; }
            case FLIGHT_STALL -> { lead.xRot = -.5F + .3F * Mth.sin(age * .8F); rear.xRot = -.1F - .3F * Mth.sin(age * .8F); }
            case FLIGHT_OUT -> { lead.xRot = -.4F; rear.xRot = -.12F; lead.zRot = .1F * in; rear.zRot = -.14F * in; }
            case FLIGHT_FOLD -> { lead.xRot = rear.xRot = .02F * Mth.sin(time * 2.7F); lead.zRot = rear.zRot = 0; }
            default -> { return; }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
    private static void kick(ModelPart kicks, ModelPart stands, float from, float out, float rest, float high, float hit, float across) {
        // Up past where it's going, and down on it.
        kicks.xRot = Mth.lerp(rest, Mth.lerp(out, high, hit), 0); kicks.yRot = across * (1 - 2 * out) * (1 - rest);
        stands.xRot = Mth.lerp(rest, .35F, 0);
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        (main ? h.main() : h.off()).by(0, work(pose, age, time) * (main ? .3 : -.3), 0).apply(stack, side);
    }
}
