package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.invisibility.ForceMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import java.util.EnumMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.ability.ArmPose.*;
import static com.jayptucker.heroesevolved.client.ArmScores.*;

/**
 * Invisibility's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first},
 * from {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). Open hands, always: a palm flat on something nobody can
 * see, two fingers that move it, both arms round nothing. The timing is {@link ForceMotion}'s, which bends the body under them.
 * The Bounce and the awakening are still in {@code PowerArmPoses}.
 */
public final class ForcePoses {
    private ForcePoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    private static final Arms EASY = both(-.04, 0, .12);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST,
            RAISED = FirstHand.RAISED, UP = FirstHand.UP;
    /** Flat, fingers up, on whatever's there. */
    private static final FirstHand PALM = AHEAD.by(.02, .04, -.04).turned(-22, 0);
    /** Putting it down, or getting under it. */
    private static final FirstHand DOWN = AHEAD.by(.06, -.22, .08).turned(28, 0);
    /** Open, and off to one side of the view. */
    private static final FirstHand ASIDE = OPEN.by(.24, .02, 0).turned(8, -20);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // One palm, not quite straight; the other hand's by the ribs, in case.
        score(FORCE_HOLD, 1).arms(0, arms(-.9, -.1, .15, -.3, .2, .1), null).arms(3, arms(-1.42, .06, .1, -.55, .5, .12), Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(3, PALM, GONE, Ease.SMOOTH);
        SCORES.put(FORCE_SHIELD, SCORES.get(FORCE_HOLD));
        // The elbow takes it.
        score(FORCE_GIVE, 1).arms(0, arms(-1.42, .06, .1, -.55, .5, .12), null).arms(1.2, arms(-1.05, -.3, .22, -.8, .7, .1), Ease.SNAP).arms(8, arms(-1.42, .06, .1, -.55, .5, .12), Ease.SMOOTH)
                .hands(0, PALM, GONE, null).hands(1.2, PALM.by(.05, -.02, .16).turned(14, 6), GONE, Ease.SNAP).hands(8, PALM, GONE, Ease.SMOOTH);
        score(FORCE_KNOCKED, 0).arms(0, arms(-1.42, .06, .1, -.55, .5, .12), null).arms(1.5, arms(-1.7, -.5, .85, -1.0, -.45, .95), Ease.SNAP).arms(5, arms(-.9, -.3, .7, -.55, -.2, .7), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, PALM, GONE, null).hands(1.5, UP.by(-.12, 0, 0), ASIDE.by(.1, .04, 0), Ease.SNAP).hands(5, ASIDE, ASIDE.by(.08, -.12, 0), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // Forearm along it, and the other hand on that wrist.
        score(FORCE_RUN, 0).arms(0, both(-.6, .2, .1), null).arms(3, arms(-1.35, .95, .1, -1.2, .95, .05), Ease.SNAP)
                .hands(0, LOW, LOW, null).hands(3, CHEST.by(-.06, .16, -.08), CHEST.by(.04, .02, -.06), Ease.SNAP);
        score(FORCE_SET, 0).arms(0, both(-1.0, 0, .1), null).arms(3, both(-1.05, -.06, .22), Ease.SMOOTH).arms(8, both(-.8, -.15, .34), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, DOWN, DOWN.by(0, -.02, .02), Ease.SMOOTH).hands(8, DOWN.by(.07, .03, 0), DOWN.by(.07, 0, .02), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        // Just where their fist was going.
        score(FORCE_SORE, 1).arms(0, arms(-.6, 0, .2, -.2, 0, .1), null).arms(1.5, arms(-1.62, -.12, .1, .25, 0, .4), Ease.SNAP).arms(5, arms(-1.5, -.16, .12, .25, 0, .4), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(1.5, PALM.by(.02, .06, -.06), GONE, Ease.SNAP).hands(5, PALM.by(.04, .04, 0), GONE, Ease.SMOOTH).hands(12, LOW, GONE, Ease.SMOOTH);
        // Up, and round the handle of something with no handle.
        score(FORCE_PARASOL, 0).arms(0, arms(-2.2, 0, .1, -.3, 0, .2), null).arms(4, arms(-3.02, .1, .08, -.25, 0, .5), Ease.SMOOTH)
                .hands(0, RAISED, LOW, null).hands(4, RAISED.by(-.06, .1, 0), LOW, Ease.SMOOTH);
        // Flat on the palm, back over the hip.
        score(FORCE_DRAW, 0).arms(0, arms(-.5, 0, .2, -.6, .2, .1), null).arms(5, arms(-.75, -.9, .75, -1.15, .7, 0), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, FirstHand.HIP.by(-.04, .08, .0), CHEST.by(-.04, .08, -.08), Ease.SMOOTH);
        score(FORCE_THROW, 0.6).arms(0, arms(-.75, -.9, .75, -1.15, .7, 0), null).arms(1.8, arms(-1.5, -.25, .15, -.2, 0, .7), Ease.DRIVE).arms(6, arms(-1.35, .95, 0, .35, 0, .7), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, FirstHand.HIP, CHEST, null).hands(1.8, AHEAD.by(.04, .06, -.1), GONE, Ease.DRIVE).hands(6, PALM.by(-.36, -.04, 0), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Palms up, and slowly.
        score(FORCE_LIFT, 0.3).arms(0, both(-.55, .1, .12), null).arms(3, both(-.5, .1, .16), Ease.SMOOTH).arms(12, both(-1.95, -.05, .28), Ease.SMOOTH).arms(24, EASY, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(3, DOWN.by(0, -.04, 0), DOWN.by(0, -.05, .02), Ease.SMOOTH).hands(12, OPEN.by(.04, .16, 0), OPEN.by(.04, .13, .03), Ease.SMOOTH).hands(24, LOW, LOW, Ease.SMOOTH);
        // The arms go up as the feet go down.
        score(FORCE_STAMP, 0).arms(0, both(-.3, 0, .4), null).arms(1.5, both(-.55, -.1, 1.35), Ease.SNAP).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(1.5, ASIDE, ASIDE, Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        score(FORCE_SHOVE, 1).arms(0, both(-1.0, -.15, .3), null).arms(3, arms(-1.52, .1, .06, -1.42, .14, .06), Ease.DRIVE).arms(8, arms(-1.55, .08, .04, -1.5, .1, .04), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(.06, .04, .04), CHEST.by(.06, .02, .04), null).hands(3, PALM.by(0, .02, -.12), PALM.by(0, -.02, -.08), Ease.DRIVE).hands(8, PALM.by(-.01, .04, -.16), PALM.by(-.01, .01, -.14), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FORCE_PUSH, SCORES.get(FORCE_SHOVE));
        // In at one hand, across, and out of the other.
        score(FORCE_HANDBACK, 1).arms(0, arms(-1.45, 0, .1, -.6, .4, .1), null).arms(3, arms(-.9, .9, .1, -1.55, -.05, .05), Ease.DRIVE).arms(7, arms(-.7, .8, .1, -1.57, -.1, .04), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, PALM.by(0, 0, .06), LOW, null).hands(3, CHEST, PALM.by(-.02, .05, -.12), Ease.DRIVE).hands(7, CHEST.by(.06, -.06, 0), PALM.by(0, .05, -.14), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Arms in, one over the other, like shutting a coat.
        score(FORCE_FOLD, 0).arms(0, both(-.7, 0, .3), null).arms(5, arms(-.95, .95, 0, -.7, .95, 0), Ease.SMOOTH).arms(9, arms(-.9, 1.05, 0, -.65, 1.02, 0), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(5, CHEST.by(-.08, .08, 0), CHEST.by(-.06, -.04, 0), Ease.SMOOTH).hands(9, CHEST.by(-.1, -.06, .06), CHEST.by(-.08, -.16, .06), Ease.SMOOTH).hands(11.5, GONE, GONE, Ease.SMOOTH);
        SCORES.put(OPTICAL_VEIL, SCORES.get(FORCE_FOLD));
        // Round the shins.
        score(FORCE_CURL, 0).arms(0, both(-.6, 0, .3), null).arms(4, both(-1.0, .5, .12), Ease.SNAP)
                .hands(0, LOW, LOW, null).hands(4, CHEST.by(.04, -.02, -.06), CHEST.by(.04, -.05, -.04), Ease.SNAP);
        score(FORCE_GATHER, 0).arms(0, both(-1.0, -.5, .8), null).arms(6, both(-1.05, .62, .05), Ease.SMOOTH).arms(12, both(-1.1, .72, 0), Ease.SMOOTH)
                .hands(0, ASIDE, ASIDE, null).hands(6, CHEST, CHEST, Ease.SMOOTH).hands(12, CHEST.by(-.06, .04, .03), CHEST.by(-.06, .02, .04), Ease.SMOOTH);
        score(FORCE_CLOSE, 1).arms(0, arms(-1.4, -.2, .2, -.3, 0, .1), null).arms(5, arms(-1.3, .12, 0, -.75, .6, .1), Ease.DRIVE).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(-.04, .04, -.08), GONE, null).hands(5, AHEAD.by(-.04, .02, .06), LOW, Ease.DRIVE).hands(14, LOW, LOW, Ease.SMOOTH);
        score(FORCE_FIST, 1).arms(0, both(-1.1, -.25, .3), null).arms(3, arms(-1.4, .36, 0, -1.25, .4, 0), Ease.SMOOTH).arms(7, arms(-1.3, .42, 0, -1.15, .46, 0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, AHEAD.by(-.12, 0, -.02), AHEAD.by(-.1, -.06, .02), Ease.SMOOTH).hands(7, AHEAD.by(-.13, -.02, .06), AHEAD.by(-.11, -.08, .1), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // A palm across a window.
        score(FORCE_CLEAR, 0.3).arms(0, arms(-1.4, .9, 0, -.2, 0, .1), null).arms(9, arms(-1.45, -.75, .25, -.25, 0, .2), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, PALM.by(-.4, .04, 0), GONE, null).hands(9, PALM.by(.26, .06, .02), GONE, Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        // Two fingers.
        score(FORCE_QUIET, 0.8).arms(0, EASY, null).arms(4, arms(-1.12, .05, .1, -.05, 0, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(4, AHEAD.by(.04, -.06, .1), GONE, Ease.SMOOTH).hands(14, LOW, GONE, Ease.SMOOTH);
        // Out for balance, palms down.
        score(FORCE_STEPS, 0).arms(0, both(-.2, 0, .3), null).arms(3, arms(-.5, -.1, .95, -.25, 0, 1.15), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, ASIDE.by(.02, -.12, 0), ASIDE.by(.04, -.1, 0), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(FORCE_RIDE, 0).arms(0, both(-.2, 0, .3), null).arms(5, arms(-.62, -.2, .82, .3, 0, 1.0), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, ASIDE.by(.05, -.12, 0), ASIDE.by(.07, -.1, .04), Ease.SMOOTH);
        score(FORCE_ROUND, 0).arms(0, arms(-1.4, .8, .05, -.3, 0, .2), null).arms(9, arms(-1.45, -.6, .4, -.4, -.2, .6), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, PALM.by(-.38, 0, 0), LOW, null).hands(9, PALM.by(.24, .04, .02), LOW, Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        // Open, and they've nothing in them.
        score(FORCE_GOES, 0).arms(0, both(-1.1, .72, 0), null).arms(1.8, both(-.7, -.35, 1.25), Ease.SNAP).arms(8, both(-.6, -.3, 1.1), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1.8, ASIDE.by(0, .02, -.04), ASIDE.by(0, .02, -.04), Ease.SNAP).hands(8, ASIDE.by(.04, -.03, 0), ASIDE.by(.04, -.04, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FORCE_NOVA, SCORES.get(FORCE_GOES));
        // A palm. It stops short of them, and it gets there anyway.
        score(FORCE_CROSS, 1).arms(0, arms(-.9, -.1, .2, -1.15, .25, .1), null).arms(1.5, arms(-1.5, .02, .04, -.8, .6, .1), Ease.DRIVE).arms(4, arms(-1.46, 0, .05, -.8, .6, .1), Ease.SMOOTH).arms(9, arms(-1.0, .3, .1, -1.15, .25, .1), Ease.SMOOTH)
                .hands(0, CHEST, OPEN.by(.04, -.08, .04), null).hands(1.5, PALM.by(-.04, .04, -.12), LOW, Ease.DRIVE).hands(4, PALM.by(-.03, .03, -.08), LOW, Ease.SMOOTH).hands(9, LOW, LOW, Ease.SMOOTH);
        // Backhanded, from the far shoulder.
        score(FORCE_FAN, 0.8).arms(0, arms(-.7, .4, .1, -1.35, 1.0, 0), null).arms(2, arms(-.6, .4, .1, -1.5, -.35, .15), Ease.DRIVE).arms(6, arms(-.6, .3, .1, -1.35, -.8, .5), Ease.SMOOTH).arms(12, arms(-1.0, .3, .1, -1.15, .25, .1), Ease.SMOOTH)
                .hands(0, LOW, PALM.by(-.42, -.02, .04), null).hands(2, LOW, PALM.by(.04, .05, -.1), Ease.DRIVE).hands(6, LOW, ASIDE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(FORCE_DOOR, 1).arms(0, both(-1.15, -.3, .5), null).arms(3, both(-1.5, -.05, .12), Ease.DRIVE).arms(8, both(-1.54, -.04, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.1, .02, .1), OPEN.by(.1, .02, .1), null).hands(3, PALM.by(.08, .03, -.12), PALM.by(.08, .03, -.12), Ease.DRIVE).hands(8, PALM.by(.08, .05, -.15), PALM.by(.08, .05, -.15), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(FORCE_SHIN, 0).arms(0, arms(-.5, -.3, .3, -.9, .4, .1), null).arms(2, arms(-1.2, .35, .05, -.9, .9, 0), Ease.DRIVE).arms(6, arms(-1.2, .5, .05, -.9, .9, 0), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, DOWN.by(-.08, .02, -.1), GONE, Ease.DRIVE).hands(6, DOWN.by(-.16, .02, -.08), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(FORCE_SIDESTEP, 0).arms(0, both(-.8, 0, .2), null).arms(1.5, arms(-1.4, -.25, .3, -1.25, -.25, .35), Ease.SNAP).arms(9, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(1.5, PALM.by(.12, 0, 0), PALM.by(.12, -.03, .03), Ease.SNAP).hands(9, LOW, LOW, Ease.SMOOTH);
        // Round behind them, and to.
        score(FORCE_BUBBLE, 0.8).arms(0, arms(-.9, -.6, .6, -.6, .3, .1), null).arms(6, arms(-1.45, .25, .05, -1.0, -.1, .4), Ease.SMOOTH).arms(20, EASY, Ease.SMOOTH)
                .hands(0, ASIDE, LOW, null).hands(6, PALM.by(-.08, .02, -.06), OPEN.by(.06, -.08, .04), Ease.SMOOTH).hands(20, LOW, LOW, Ease.SMOOTH);
        score(FORCE_CRUSH, 1).arms(0, both(-1.4, -.3, .45), null).arms(ForceMotion.CLOSED, both(-1.45, .36, 0), Ease.SMOOTH)
                .hands(0, ASIDE.by(-.06, .02, -.08), ASIDE.by(-.06, .02, -.08), null).hands(ForceMotion.CLOSED, AHEAD.by(-.12, .02, -.04), AHEAD.by(-.12, 0, -.02), Ease.SMOOTH);
        score(FORCE_BUILD, 0).arms(0, both(-.6, 0, .2), null).arms(8, arms(-2.25, -.1, .4, -2.05, -.15, .5), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(8, RAISED.by(.02, .06, 0), RAISED.by(.04, .02, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        // One hand stays with whoever's still standing there.
        score(OPTICAL_SPLIT, 0).arms(0, EASY, null).arms(5, arms(-.6, -.4, .9, -.6, .7, .1), Ease.SMOOTH).arms(9, arms(-.55, -.4, .85, -.6, .7, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, ASIDE.by(.02, -.02, 0), CHEST, Ease.SMOOTH).hands(9, ASIDE.by(.04, -.04, 0), CHEST, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(OPTICAL_DISPERSE, 0).arms(0, both(-.9, .8, 0), null).arms(3, arms(-.5, -.2, .95, -.35, -.2, 1.1), Ease.SNAP).arms(8, arms(-.4, -.1, .6, -.3, -.1, .7), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, ASIDE, ASIDE.by(0, -.03, .02), Ease.SNAP).hands(8, LOW, LOW, Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
    }

    public static boolean owns(ArmPose pose) { return pose == FORCE_WEAVE || SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = pose == FORCE_WEAVE ? SCORES.get(FORCE_HOLD) : SCORES.get(pose);
        pose(s, pose == FORCE_WEAVE ? weave(age) : s.arms(age), aimX, aimY, main, off, inward, work(pose, ageInTicks));
        legs(model, pose, age, ageInTicks);
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        FirstHand hand;
        if (pose == FORCE_WEAVE) {
            // Over, and under: whichever's in front is the one with a pane on it.
            float turn = Mth.sin(age * Mth.PI / ForceMotion.WOVEN) * (main ? 1 : -1);
            hand = CHEST.by(.06, .1, -.04).to(PALM.by(.02, .02, -.08), .5F + .5F * turn);
        } else {
            Hands h = SCORES.get(pose).hands(age);
            hand = main ? h.main() : h.off();
        }
        hand.by(0, work(pose, time) * (main ? .3 : -.3), 0).apply(stack, side);
    }

    /** One hand past the other, and again, for as long as there's somebody to put them round. */
    private static Arms weave(float age) {
        float k = .5F + .5F * Mth.sin(age * Mth.PI / ForceMotion.WOVEN);
        return arms(-.85, .75, .05, -1.5, -.1, .1).to(arms(-1.5, -.1, .1, -.85, .75, .05), k);
    }

    /** A hand on something still: hardly anything. Something that's fighting it: it shakes. */
    private static float work(ArmPose pose, float time) {
        return switch (pose) {
            case FORCE_CRUSH, FORCE_FIST -> .03F * Mth.sin(time * 2.1F);
            case FORCE_GATHER -> .022F * Mth.sin(time * 1.9F);
            case FORCE_QUIET, FORCE_FOLD, OPTICAL_VEIL -> 0;
            default -> .012F * Mth.sin(time * .2F);
        };
    }

    /** Off the ground the legs are theirs to fold; on it they stand where the body puts them. */
    private static void legs(PlayerModel<?> model, ArmPose pose, float age, float time) {
        ModelPart right = model.rightLeg, left = model.leftLeg;
        switch (pose) {
            case FORCE_CURL -> { float k = Beats.move(age, 0, 4, Ease.SNAP); right.xRot = -1.75F * k; left.xRot = -1.62F * k; right.zRot = .05F; left.zRot = -.05F; }
            case FORCE_PARASOL -> { right.xRot = .12F + .1F * Mth.sin(time * .16F); left.xRot = -.22F + .1F * Mth.sin(time * .16F + 1); right.zRot = .06F; left.zRot = -.06F; }
            case FORCE_STAMP -> {
                // Knees up, and down: straight, and together, by the time there's a pane under them.
                float up = 1 - Beats.move(age, 0, 1.5F, Ease.DRIVE), off = Beats.move(age, 3, 8, Ease.SMOOTH) * (1 - Beats.move(age, 8, 12, Ease.SMOOTH));
                right.xRot = -1.2F * up - .7F * off; left.xRot = -1.1F * up - .35F * off;
            }
            case FORCE_STEPS -> { float k = Beats.move(age, 0, 3, Ease.SMOOTH) * (1 - Beats.move(age, 7, 12, Ease.SMOOTH)); right.xRot = Mth.lerp(k, right.xRot, -1.05F); left.xRot = Mth.lerp(k, left.xRot, .18F); }
            case FORCE_RIDE -> { float k = Beats.move(age, 0, 5, Ease.SMOOTH), sway = .05F * Mth.sin(time * .2F); right.xRot = Mth.lerp(k, right.xRot, -.52F + sway); left.xRot = Mth.lerp(k, left.xRot, .46F - sway); right.zRot = .1F * k; left.zRot = -.1F * k; }
            case FORCE_SIDESTEP -> { float k = Beats.move(age, 0, 1.5F, Ease.SNAP) * (1 - Beats.move(age, 5, 9, Ease.SMOOTH)); right.zRot = .4F * k; left.zRot = -.14F * k; right.xRot *= 1 - k; left.xRot *= 1 - k; }
            default -> { return; }
        }
        model.rightPants.copyFrom(right);
        model.leftPants.copyFrom(left);
    }
}
