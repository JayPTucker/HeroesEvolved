package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.telepathy.TeleMotion;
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
import static com.jayptucker.heroesevolved.telepathy.TeleMotion.*;

/**
 * Telepathy's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). Small hands: two fingers at a temple, finger and thumb, a palm turned up.
 * One arm does it and the other hangs, or waits behind their back. In your own view they keep to the edges and below the middle, since
 * whoever you're looking at is what you're reading. The timing is {@link TeleMotion}'s.
 */
public final class TelepathyPoses {
    private TelepathyPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    /** Hanging, and quite at home there. */
    private static final Arms EASY = arms(-.06, 0, .08, .04, 0, .1);
    /** One hand holding the other wrist, behind their back. */
    private static final Arms BEHIND = both(.62, -.6, -.06);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP;
    /** Two fingers beside the eye, up at the side of the view; both of them up there, and further off. */
    private static final FirstHand TEMPLE = new FirstHand(.5F, -.13F, -.32F, -28, -22, 0), TEMPLES = new FirstHand(.52F, -.11F, -.3F, -24, -26, 0);
    /** Finger and thumb, there; and drawn back up to the ear. The palm turned up. Low, over the strings. */
    private static final FirstHand PINCH = AHEAD.by(-.01, .02, -.1).turned(-4, 0), EAR = RAISED.by(.02, .02, 0), PALM_UP = AHEAD.by(.01, -.05, -.04).turned(-10, 0), STRINGS = OPEN.by(-.02, .04, -.08).turned(18, 0);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // ---- The tilt: the arms have hardly heard about it
        score(MIND_LOOK, 0).arms(0, EASY, null).arms(2.5F, arms(-.5, .3, .02, .05, 0, .1), Ease.SMOOTH).arms(7, arms(-.45, .3, .02, .05, 0, .1), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2.5F, OPEN.by(.06, -.1, .06).turned(8, 0), LOW, Ease.SMOOTH).hands(7, OPEN.by(.06, -.11, .06).turned(8, 0), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        SCORES.put(MIND_DEEP, new Score(0).arms(0, arms(-.5, .3, .02, .05, 0, .1), null).arms(LIFTED, arms(-2.35, .1, -.55, .06, 0, .1), Ease.SMOOTH)
                .hands(0, OPEN.by(.06, -.1, .06).turned(8, 0), LOW, null).hands(LIFTED, TEMPLE, LOW, Ease.SMOOTH));
        // Over the edge of nothing, with an arm out in case.
        score(MIND_LOOK_DOWN, 0).arms(0, both(-.2, 0, .3), null).arms(3, arms(-.42, .24, .02, -.2, 0, .95), Ease.SMOOTH).arms(9, arms(-.4, .24, .02, -.15, 0, .85), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, OPEN.by(0, -.12, 0).turned(18, 0), LOW, Ease.SMOOTH).hands(9, OPEN.by(0, -.13, 0).turned(18, 0), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // Fingertips along them in passing.
        score(MIND_BRUSH, 0).arms(0, arms(-.9, -.5, .4, .3, 0, .12), null).arms(2, arms(-.55, -.7, .85, .35, 0, .12), Ease.SNAP).arms(8, arms(.1, -.3, .8, .3, 0, .12), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.1, 0, -.04), GONE, null).hands(2, OPEN.by(.2, 0, 0), GONE, Ease.SNAP).hands(8, WIDE.by(-.02, .06, .04), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Two fingers from their own eye to it: this one's being kept an eye on.
        score(MIND_EYE, .8).arms(0, EASY, null).arms(3, arms(-2.2, .32, -.3, .06, 0, .1), Ease.SMOOTH).arms(8, arms(-2.2, .32, -.3, .06, 0, .1), Ease.SMOOTH).arms(10.5F, arms(-1.45, .12, 0, .06, 0, .1), Ease.SNAP).arms(16, arms(-1.4, .12, 0, .06, 0, .1), Ease.SMOOTH).arms(21, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, TEMPLE, LOW, Ease.SMOOTH).hands(8, TEMPLE, LOW, Ease.SMOOTH).hands(10.5F, PINCH.by(.03, -.04, .04), LOW, Ease.SNAP).hands(16, PINCH.by(.03, -.05, .05), LOW, Ease.SMOOTH).hands(21, LOW, LOW, Ease.SMOOTH);
        score(MIND_KNEW, .4).arms(0, BEHIND, null).arms(2.5F, arms(-1.85, .16, -.1, .55, -.5, 0), Ease.SNAP).arms(8, arms(-1.75, .16, -.1, .5, -.4, 0), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, GONE, GONE, null).hands(2.5F, RAISED.by(-.06, -.04, 0), GONE, Ease.SNAP).hands(8, RAISED.by(-.05, -.06, 0), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        for (ArmPose p : new ArmPose[]{MIND_LEAN_LEFT, MIND_LEAN_RIGHT, MIND_LEAN_BACK})
            score(p, 0).arms(0, both(.3, -.3, .04), null).arms(OVER, BEHIND, Ease.SNAP).arms(7, BEHIND, Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH).hands(0, GONE, GONE, null).hands(8, GONE, GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // Palms up, elbows in: don't ask them.
        score(MIND_WHAT, 0).arms(0, both(-.3, .1, .1), null).arms(2, arms(-.95, -.55, .5, -.85, -.6, .5), Ease.SNAP).arms(8, arms(-.9, -.55, .5, -.8, -.6, .5), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, OPEN.by(.1, 0, 0).turned(-12, -14), OPEN.by(.12, -.02, .02).turned(-12, -14), Ease.SNAP).hands(8, OPEN.by(.1, -.02, 0).turned(-12, -14), OPEN.by(.12, -.04, .02).turned(-12, -14), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);

        // ---- The pluck: out to it, and back past their own ear
        score(MIND_PLUCK, 1).arms(0, arms(-1.57, .05, 0, .05, 0, .12), null).arms(PINCHED, arms(-1.57, .05, 0, .05, 0, .12), Ease.SMOOTH).arms(OUT, arms(-2.1, .2, -.3, .02, 0, .12), Ease.SNAP).arms(6.5F, arms(-2.2, .15, -.4, .02, 0, .1), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, PINCH, LOW, null).hands(PINCHED, PINCH.by(0, 0, .01), LOW, Ease.SMOOTH).hands(OUT, EAR.by(-.05, -.06, -.02), LOW, Ease.SNAP).hands(6.5F, EAR, LOW, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(MIND_PLUCK_TWO, 1).arms(0, arms(-1.57, .05, 0, -.5, .1, .1), null).arms(PINCHED, arms(-1.57, .05, 0, -.5, .1, .1), Ease.SMOOTH).arms(4.5F, arms(-1.95, .15, -.3, -1.57, .06, 0), Ease.SNAP).arms(6, arms(-1.95, .15, -.3, -1.57, .06, 0), Ease.SMOOTH)
                .arms(8.5F, both(-2.2, .12, -.42), Ease.SNAP).arms(11, both(-2.2, .12, -.42), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, PINCH, LOW, null).hands(PINCHED, PINCH.by(0, 0, .01), LOW, Ease.SMOOTH).hands(4.5F, EAR.by(-.04, -.04, 0), PINCH.by(0, -.01, 0), Ease.SNAP).hands(6, EAR.by(-.04, -.04, 0), PINCH.by(0, -.01, .01), Ease.SMOOTH)
                .hands(8.5F, EAR, EAR, Ease.SNAP).hands(11, EAR, EAR, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // Round underneath them, and up with one.
        score(MIND_SCOOP, 0).arms(0, arms(-.2, -.2, 1.1, .1, 0, .6), null).arms(4, arms(-.75, .5, .1, .15, 0, .8), Ease.DRIVE).arms(8, arms(-2.0, .3, -.2, .05, 0, .4), Ease.SNAP).arms(11, arms(-1.95, .3, -.2, .05, 0, .3), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, WIDE.by(-.06, .14, 0), LOW, null).hands(4, AHEAD.by(-.14, -.16, 0).turned(24, 8), LOW, Ease.DRIVE).hands(8, EAR.by(-.06, -.1, 0), LOW, Ease.SNAP).hands(11, EAR.by(-.05, -.1, 0), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // One finger, as they go by.
        score(MIND_LIFT, 0).arms(0, arms(-1.35, -.45, .3, .4, 0, .1), null).arms(PINCHED, arms(-1.3, -.6, .3, .4, 0, .1), Ease.SMOOTH).arms(3.5F, arms(-2.05, .2, -.2, .3, 0, .12), Ease.SNAP).arms(7, arms(-2.0, .2, -.25, .2, 0, .12), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.08, .04, -.08), GONE, null).hands(PINCHED, OPEN.by(.12, .04, -.06), GONE, Ease.SMOOTH).hands(3.5F, EAR.by(-.02, -.04, 0), GONE, Ease.SNAP).hands(7, EAR.by(.01, -.03, 0), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // A palm laid on it, and drawn away with whatever it was.
        score(MIND_SOOTHE, 1).arms(0, arms(-.9, .2, .05, .04, 0, .1), null).arms(3, arms(-1.6, .06, 0, .04, 0, .1), Ease.SMOOTH).arms(9, arms(-1.55, .06, 0, .04, 0, .1), Ease.SMOOTH).arms(13, arms(-.95, .75, 0, .04, 0, .1), Ease.SMOOTH).arms(17, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, -.1, 0), LOW, null).hands(3, AHEAD.by(0, .03, -.08).turned(-6, 0), LOW, Ease.SMOOTH).hands(9, AHEAD.by(0, .02, -.07).turned(-6, 0), LOW, Ease.SMOOTH).hands(13, CHEST.by(-.02, .03, 0), LOW, Ease.SMOOTH).hands(17, LOW, LOW, Ease.SMOOTH);
        score(MIND_CATCH, .5).arms(0, arms(-1.75, -.1, .16, .5, -.4, 0), null).arms(2, arms(-1.8, 0, .1, .5, -.4, 0), Ease.SMOOTH).arms(4.5F, arms(-1.35, .7, 0, .2, 0, .1), Ease.SNAP).arms(8, arms(-1.25, .7, 0, .1, 0, .1), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(-.08, .02, -.06), GONE, null).hands(2, RAISED.by(-.1, .01, -.05), GONE, Ease.SMOOTH).hands(4.5F, CHEST.by(-.02, .08, -.04), GONE, Ease.SNAP).hands(8, CHEST.by(-.02, .06, -.03), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);

        // ---- The give: from the ear, out, and left there
        score(MIND_GIVE, 1).arms(0, arms(-2.15, .15, -.35, .04, 0, .1), null).arms(GIVEN, arms(-1.52, -.06, .04, .04, 0, .12), Ease.SNAP).arms(ELSEWHERE, arms(-1.35, -.16, .08, .04, 0, .12), Ease.SMOOTH).arms(8.5F, arms(-1.25, -.16, .08, .04, 0, .12), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, EAR, LOW, null).hands(GIVEN, PALM_UP.by(0, .04, -.05), LOW, Ease.SNAP).hands(ELSEWHERE, PALM_UP.by(.04, 0, 0), LOW, Ease.SMOOTH).hands(8.5F, PALM_UP.by(.06, -.03, .02), LOW, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(MIND_PRESS_IN, 1).arms(0, both(-1.5, .14, .02), null).arms(4, arms(-1.58, .24, 0, -1.5, .28, 0), Ease.DRIVE).arms(11, arms(-1.6, .3, 0, -1.5, .32, 0), Ease.SMOOTH).arms(17, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(4, AHEAD.by(-.06, .01, -.1), AHEAD.by(-.04, -.04, -.08), Ease.DRIVE).hands(11, AHEAD.by(-.1, .02, -.14), AHEAD.by(-.08, -.03, -.12), Ease.SMOOTH).hands(17, LOW, LOW, Ease.SMOOTH);
        // Salt on chips.
        score(MIND_SPRINKLE, 0).arms(0, arms(-1.7, .1, 0, -.1, 0, .5), null).arms(2.5F, arms(-1.15, .2, 0, -.1, 0, .75), Ease.SMOOTH).arms(9, arms(-1.05, .2, 0, -.1, 0, .7), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(.02, .06, 0), LOW, null).hands(2.5F, AHEAD.by(-.02, -.04, -.06).turned(24, 0), LOW, Ease.SMOOTH).hands(9, AHEAD.by(-.02, -.06, -.05).turned(24, 0), LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(MIND_TOSS, 0).arms(0, arms(.75, 0, .2, -.3, .1, .1), null).arms(1, arms(.85, 0, .2, -.35, .1, .1), Ease.SMOOTH).arms(3.5F, arms(-1.25, .1, .04, .3, 0, .14), Ease.DRIVE).arms(6, arms(-1.35, 0, .1, .25, 0, .14), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, GONE, LOW, null).hands(1, GONE, LOW, Ease.SMOOTH).hands(3.5F, PALM_UP.by(0, -.02, -.06), GONE, Ease.DRIVE).hands(6, PALM_UP.by(.05, .02, -.02), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        SCORES.put(MIND_BECKON, new Score(1).arms(0, arms(-.7, .1, .06, .04, 0, .1), null).arms(3, arms(-1.35, .02, .04, .04, 0, .1), Ease.SMOOTH).arms(14, arms(-1.35, .02, .04, .04, 0, .1), Ease.SMOOTH).arms(19, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, -.14, 0), LOW, null).hands(3, PALM_UP, LOW, Ease.SMOOTH).hands(14, PALM_UP, LOW, Ease.SMOOTH).hands(19, LOW, LOW, Ease.SMOOTH));
        // In at the off hand, across, and out of the other.
        score(MIND_PASS_ON, .4).arms(0, arms(-.7, .5, 0, -1.5, -.4, .3), null).arms(PINCHED, arms(-.8, .6, 0, -1.5, -.3, .3), Ease.SMOOTH).arms(4.5F, arms(-1.45, -.45, .3, -.9, .6, 0), Ease.DRIVE).arms(7, arms(-1.35, -.5, .32, -.7, .5, 0), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, CHEST, OPEN.by(.08, .04, -.06), null).hands(PINCHED, CHEST.by(-.04, .02, 0), OPEN.by(.06, .04, -.04), Ease.SMOOTH).hands(4.5F, OPEN.by(.1, .05, -.08), CHEST.by(-.04, .02, 0), Ease.DRIVE).hands(7, OPEN.by(.12, .02, -.05), CHEST.by(0, -.04, 0), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        SCORES.put(MIND_OFFER, new Score(1).arms(0, arms(-.8, .1, .05, .04, 0, .1), null).arms(3, arms(-1.45, .02, .03, .04, 0, .1), Ease.SMOOTH).hands(0, OPEN.by(.04, -.12, 0), LOW, null).hands(3, PALM_UP.by(0, .02, -.02), LOW, Ease.SMOOTH));
        score(MIND_SELF, 0).arms(0, arms(-1.2, .5, 0, .04, 0, .1), null).arms(4, arms(-2.35, .1, -.55, .04, 0, .1), Ease.SMOOTH).arms(7, arms(-2.35, .1, -.55, .04, 0, .1), Ease.SMOOTH).arms(9, arms(-2.3, -.2, -.05, -.5, -.3, .3), Ease.SNAP).arms(13, arms(-2.1, -.2, 0, -.45, -.3, .3), Ease.SMOOTH).arms(17, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(.04, .04, 0), LOW, null).hands(4, TEMPLE.by(-.03, -.02, 0), LOW, Ease.SMOOTH).hands(7, TEMPLE.by(-.03, -.02, 0), LOW, Ease.SMOOTH).hands(9, RAISED.by(.02, .06, 0), LOW, Ease.SNAP).hands(13, RAISED.by(.02, .04, 0), LOW, Ease.SMOOTH).hands(17, LOW, LOW, Ease.SMOOTH);
        // Hands over their ears, which doesn't help at all.
        SCORES.put(MIND_NOISE, new Score(0).arms(0, both(-1.4, .1, .2), null).arms(3, arms(-2.5, .1, -.62, -2.42, .14, -.58), Ease.SNAP).hands(0, OPEN, OPEN, null).hands(3, TEMPLES.by(-.03, -.03, -.02), TEMPLES.by(-.03, -.05, -.02), Ease.SNAP));

        // ---- Together
        // One out to them, and one on their own chest.
        score(MIND_LINK, 1).arms(0, arms(-.7, .3, .04, -.6, .5, 0), null).arms(2.5F, arms(-1.5, .04, .02, -1.05, .92, 0), Ease.SMOOTH).arms(9, arms(-1.45, .04, .02, -1.05, .92, 0), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, -.1, 0), CHEST.by(0, -.1, 0), null).hands(2.5F, PALM_UP.by(0, .03, -.03), CHEST.by(-.08, .02, .02), Ease.SMOOTH).hands(9, PALM_UP.by(0, .02, -.02), CHEST.by(-.08, .01, .02), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(MIND_GATHER, 0).arms(0, both(-.4, .1, .2), null).arms(5, arms(-1.35, -1.1, .1, -1.3, -1.15, .1), Ease.SMOOTH).arms(7, arms(-1.35, -1.15, .1, -1.3, -1.2, .1), Ease.SMOOTH).arms(11, arms(-1.1, .88, 0, -1.0, .92, 0), Ease.DRIVE).arms(14.5F, arms(-1.05, .88, 0, -.95, .92, 0), Ease.SMOOTH).arms(19, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, WIDE.by(-.06, .2, 0), WIDE.by(-.06, .18, 0), Ease.SMOOTH).hands(7, WIDE.by(-.06, .2, 0), WIDE.by(-.06, .18, 0), Ease.SMOOTH).hands(11, CHEST.by(-.08, .08, -.04), CHEST.by(-.06, 0, -.02), Ease.DRIVE).hands(14.5F, CHEST.by(-.08, .06, -.03), CHEST.by(-.06, -.02, -.01), Ease.SMOOTH).hands(19, LOW, LOW, Ease.SMOOTH);
        // An arm up, and something's going to land on it.
        score(MIND_BIRD, 0).arms(0, arms(-.8, 0, .1, .1, 0, .3), null).arms(4, arms(-2.55, -.1, .2, -.05, 0, .7), Ease.SMOOTH).arms(14, arms(-2.5, -.1, .2, -.05, 0, .6), Ease.SMOOTH).arms(19, EASY, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(4, RAISED.by(-.04, .16, -.02), LOW, Ease.SMOOTH).hands(14, RAISED.by(-.04, .14, -.02), LOW, Ease.SMOOTH).hands(19, LOW, LOW, Ease.SMOOTH);
        // From behind them, over, and on down the road.
        score(MIND_THIS_WAY, .5).arms(0, arms(-2.9, -.1, .4, .4, 0, .12), null).arms(1, arms(-2.95, -.1, .4, .4, 0, .12), Ease.SMOOTH).arms(4, arms(-1.4, .1, .05, .5, 0, .14), Ease.DRIVE).arms(7, arms(-1.3, .1, .05, .4, 0, .14), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(.06, .14, .04), GONE, null).hands(1, RAISED.by(.06, .15, .05), GONE, Ease.SMOOTH).hands(4, AHEAD.by(0, 0, -.1), GONE, Ease.DRIVE).hands(7, AHEAD.by(.01, -.03, -.08), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(MIND_HUSH, 0).arms(0, arms(-1.2, .5, 0, .05, 0, .1), null).arms(2.5F, arms(-1.98, .56, -.06, .05, 0, .1), Ease.SMOOTH).arms(10, arms(-1.98, .56, -.06, .05, 0, .1), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(2.5F, CHEST.by(-.16, .16, .02).turned(26, 10), LOW, Ease.SMOOTH).hands(10, CHEST.by(-.16, .15, .02).turned(26, 10), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(MIND_DUCK, 0).arms(0, both(-1.6, 0, .2), null).arms(2, arms(-.95, 0, .3, -.85, 0, .35), Ease.SNAP).arms(8, arms(-.75, 0, .3, -.68, 0, .35), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.02, .06, 0), OPEN.by(.02, .06, 0), null).hands(2, OPEN.by(.02, -.08, -.04).turned(16, 0), OPEN.by(.04, -.1, -.02).turned(16, 0), Ease.SNAP).hands(8, OPEN.by(.02, -.12, -.04).turned(18, 0), OPEN.by(.04, -.14, -.02).turned(18, 0), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);

        // ---- The strings: low, fingers down
        // Both hands into it, and then nobody's holding them up.
        SCORES.put(MIND_STEP_IN, new Score(.7).arms(0, both(-1.4, .1, .06), null).arms(3, both(-1.62, .02, .04), Ease.DRIVE).arms(8, arms(-.5, 0, .02, -.42, 0, .03), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, AHEAD.by(-.02, .02, -.12), AHEAD.by(0, 0, -.1), Ease.DRIVE).hands(8, LOW, LOW, Ease.SMOOTH));
        SCORES.put(MIND_ARMS_LENGTH, new Score(.4).arms(0, both(-.7, .1, .1), null).arms(4, both(-1.2, .08, .08), Ease.SMOOTH).hands(0, OPEN.by(0, -.12, 0), OPEN.by(0, -.12, 0), null).hands(4, STRINGS, STRINGS, Ease.SMOOTH));
        SCORES.put(TELE_PUPPET, SCORES.get(MIND_ARMS_LENGTH));
        // One wrist goes up, and comes down.
        score(MIND_STRING_BLOW, .4).arms(0, arms(-1.95, .1, .12, -1.1, .1, .08), null).arms(2, arms(-.8, .1, .06, -1.4, .1, .08), Ease.DRIVE).arms(4, arms(-.8, .1, .06, -1.35, .1, .08), Ease.SMOOTH).arms(8, both(-1.2, .08, .08), Ease.SMOOTH)
                .hands(0, RAISED.by(-.04, 0, -.06), STRINGS, null).hands(2, STRINGS.by(0, -.14, -.02).turned(10, 0), STRINGS.by(0, .05, 0), Ease.DRIVE).hands(4, STRINGS.by(0, -.13, -.02).turned(10, 0), STRINGS.by(0, .04, 0), Ease.SMOOTH).hands(8, STRINGS, STRINGS, Ease.SMOOTH);
        score(MIND_WINGS, 0).arms(0, both(-.3, 0, .5), null).arms(3, both(-.2, 0, 1.5), Ease.SMOOTH).arms(12, both(-.2, 0, 1.4), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, OPEN.by(.24, .05, 0).turned(0, -20), OPEN.by(.24, .05, 0).turned(0, -20), Ease.SMOOTH).hands(12, OPEN.by(.24, .04, 0).turned(0, -20), OPEN.by(.24, .04, 0).turned(0, -20), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // At somebody's back, and it's their own.
        score(MIND_ON_YOU_GO, .8).arms(0, both(-1.45, .06, .04), null).arms(1.5F, both(-1.6, .04, .04), Ease.SNAP).arms(5, arms(-1.1, -.2, .14, -1.0, -.25, .16), Ease.SMOOTH).arms(10, arms(-.8, -.1, .14, -.5, -.1, .16), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(1.5F, AHEAD.by(0, .02, -.12), AHEAD.by(0, 0, -.12), Ease.SNAP).hands(5, OPEN.by(.04, 0, 0).turned(-8, -8), OPEN.by(.05, -.02, 0).turned(-8, -8), Ease.SMOOTH).hands(10, OPEN.by(.06, -.12, 0), OPEN.by(.08, -.16, 0), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // Every finger at once.
        score(MIND_LET_GO, .3).arms(0, both(-1.2, .08, .08), null).arms(2.5F, arms(-1.6, -.4, .3, -1.5, -.45, .3), Ease.SNAP).arms(8, arms(-1.45, -.4, .3, -1.35, -.45, .3), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, STRINGS, STRINGS, null).hands(2.5F, OPEN.by(.1, .08, 0).turned(8, -12), OPEN.by(.12, .06, 0).turned(8, -12), Ease.SNAP).hands(8, OPEN.by(.11, .04, 0).turned(6, -12), OPEN.by(.13, .02, 0).turned(6, -12), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // One finger up: wait there.
        score(MIND_ONE_SECOND, .7).arms(0, arms(-1.1, .2, .04, .4, -.3, 0), null).arms(OVER, arms(-1.8, .1, .02, .5, -.45, 0), Ease.SNAP).arms(9, arms(-1.75, .1, .02, .5, -.45, 0), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, OPEN, GONE, null).hands(OVER, RAISED.by(-.08, -.02, -.06), GONE, Ease.SNAP).hands(9, RAISED.by(-.08, -.03, -.06), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // From both temples, and out to every one of them.
        score(MIND_EVERYONE, 0).arms(0, both(-2.4, .14, -.58), null).arms(2, both(-2.42, .14, -.6), Ease.SMOOTH).arms(5, arms(-2.35, -.3, .75, -2.25, -.3, .8), Ease.SNAP).arms(16, arms(-2.25, -.3, .85, -2.15, -.3, .9), Ease.SMOOTH).arms(23, EASY, Ease.SMOOTH)
                .hands(0, TEMPLES, TEMPLES, null).hands(2, TEMPLES.by(-.02, 0, 0), TEMPLES.by(-.02, 0, 0), Ease.SMOOTH).hands(5, RAISED.by(.1, .1, -.04), RAISED.by(.1, .08, -.04), Ease.SNAP).hands(16, RAISED.by(.12, .08, -.03), RAISED.by(.12, .06, -.03), Ease.SMOOTH).hands(23, LOW, LOW, Ease.SMOOTH);

        // ---- Two Fingers: one hand does it, and the other's behind their back
        score(MIND_TAP, 1).arms(0, arms(-1.74, .08, 0, .5, -.45, 0), null).arms(1.5F, arms(-1.74, .08, 0, .5, -.45, 0), Ease.SMOOTH).arms(4, arms(-1.62, .1, .02, .5, -.45, 0), Ease.SMOOTH).arms(9, EASY, Ease.SMOOTH)
                .hands(0, PINCH.by(-.02, .06, -.08), GONE, null).hands(1.5F, PINCH.by(-.02, .06, -.08), GONE, Ease.SMOOTH).hands(4, PINCH.by(.02, .02, .02), GONE, Ease.SMOOTH).hands(9, LOW, GONE, Ease.SMOOTH);
        score(MIND_PALM, 1).arms(0, arms(-1.45, .06, 0, .55, -.45, 0), null).arms(3, arms(-1.45, .06, 0, .55, -.45, 0), Ease.SMOOTH).arms(6, arms(-1.3, .12, .02, .5, -.4, 0), Ease.SMOOTH).arms(10, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(-.04, .02, -.14).turned(-6, 4), GONE, null).hands(3, AHEAD.by(-.04, .01, -.14).turned(-6, 4), GONE, Ease.SMOOTH).hands(6, AHEAD.by(0, -.05, -.02), GONE, Ease.SMOOTH).hands(10, LOW, GONE, Ease.SMOOTH);
        // Got it by the wrist; and over it goes.
        score(MIND_WRIST, .8).arms(0, arms(-1.45, .22, 0, -1.4, .3, 0), null).arms(1, arms(-1.45, .22, 0, -1.4, .3, 0), Ease.SMOOTH).arms(4, arms(-1.05, -.5, .4, -1.9, .75, 0), Ease.DRIVE).arms(7, arms(-1.0, -.5, .4, -1.85, .75, 0), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(-.06, 0, -.06), AHEAD.by(-.02, -.04, -.04), null).hands(1, AHEAD.by(-.06, 0, -.06), AHEAD.by(-.02, -.04, -.04), Ease.SMOOTH).hands(4, OPEN.by(.1, -.08, -.02), AHEAD.by(-.1, .06, -.08), Ease.DRIVE).hands(7, OPEN.by(.1, -.1, 0), AHEAD.by(-.1, .04, -.06), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // A hand up beside the mouth, so that nobody else hears.
        score(MIND_WORD, 0).arms(0, arms(-1.8, .2, .02, .4, -.3, 0), null).arms(1.5F, arms(-2.0, .34, -.12, .55, -.45, 0), Ease.SNAP).arms(6.5F, arms(-2.0, .34, -.12, .5, -.4, 0), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(-.1, -.06, -.02), GONE, null).hands(1.5F, RAISED.by(-.14, -.04, -.04), GONE, Ease.SNAP).hands(6.5F, RAISED.by(-.14, -.05, -.04), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);

        // ---- What they had already
        // Two fingers at the temple, and the other hand out a little toward the mind.
        SCORES.put(TELE_READ, new Score(.6).arms(0, arms(-.6, .3, 0, -.2, .1, .08), null).arms(LIFTED, arms(-2.35, .1, -.55, -.95, .1, .06), Ease.SMOOTH).hands(0, OPEN.by(.04, -.1, 0), LOW, null).hands(LIFTED, TEMPLE, OPEN.by(-.04, -.08, 0), Ease.SMOOTH));
        SCORES.put(TELE_LISTEN, new Score(0).arms(0, both(-.8, .2, 0), null).arms(LIFTED, both(-2.45, .15, -.6), Ease.SMOOTH).hands(0, OPEN.by(0, -.1, 0), OPEN.by(0, -.1, 0), null).hands(LIFTED, TEMPLES, TEMPLES, Ease.SMOOTH));
        SCORES.put(TELE_COMMAND, new Score(1).arms(0, arms(-1.6, .1, 0, .3, -.2, 0), null).arms(POINTING, arms(-2.35, .1, -.5, .5, -.45, 0), Ease.SMOOTH).arms(POINTED, arms(-1.62, .02, 0, .55, -.45, 0), Ease.SNAP).arms(8, arms(-1.57, .02, 0, .5, -.4, 0), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, OPEN, GONE, null).hands(POINTING, TEMPLE, GONE, Ease.SMOOTH).hands(POINTED, PINCH.by(0, 0, -.06), GONE, Ease.SNAP).hands(8, PINCH, GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH));
        SCORES.put(TELE_WEAVE, new Score(0).arms(0, both(-.8, .3, 0), null).arms(LIFTED, both(-1.28, .36, 0), Ease.SMOOTH).hands(0, CHEST, CHEST, null).hands(LIFTED, CHEST.by(0, .04, -.1).turned(0, 12), CHEST.by(0, .04, -.1).turned(0, 12), Ease.SMOOTH));
        // An open palm to them, and the other hand on the heart.
        SCORES.put(TELE_PERSUADE, new Score(1).arms(0, arms(-.5, .1, .04, -.4, .4, 0), null).arms(REACHED, arms(-1.45, .02, .03, -1.02, .88, 0), Ease.SMOOTH).hands(0, OPEN.by(.04, -.14, 0), LOW, null).hands(REACHED, PALM_UP.by(0, .02, -.02), CHEST.by(-.08, 0, .02), Ease.SMOOTH));
        SCORES.put(TELE_MEMORY, new Score(0).arms(0, arms(-1.2, .3, .1, .04, 0, .1), null).arms(LIFTED, arms(-1.92, -.1, 0, .04, 0, .1), Ease.SMOOTH).arms(SWEPT, arms(-1.85, .72, 0, .04, 0, .1), Ease.SMOOTH)
                .hands(0, OPEN.by(.1, -.04, 0), LOW, null).hands(LIFTED, OPEN.by(.06, .06, -.02), LOW, Ease.SMOOTH).hands(SWEPT, CHEST.by(-.12, .12, -.08).turned(0, 14), LOW, Ease.SMOOTH));
        SCORES.put(TELE_HIVE, new Score(0).arms(0, both(-.8, .1, .1), null).arms(TeleMotion.RAISED, arms(-2.1, 0, -.1, -2.0, 0, -.1), Ease.SMOOTH).arms(OPENING, arms(-2.1, 0, -.1, -2.0, 0, -.1), Ease.SMOOTH).arms(OPENED, arms(-1.4, -1.1, .1, -1.35, -1.15, .1), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(TeleMotion.RAISED, RAISED.by(-.04, 0, -.02), RAISED.by(-.04, -.02, -.02), Ease.SMOOTH).hands(OPENING, RAISED.by(-.04, 0, -.02), RAISED.by(-.04, -.02, -.02), Ease.SMOOTH).hands(OPENED, OPEN.by(.24, .04, 0).turned(0, -26), OPEN.by(.24, .03, 0).turned(0, -26), Ease.SMOOTH));
        // Fingers at both temples as every mind near floods in; then flung open, low and wide, out of the view.
        SCORES.put(TELE_AWAKEN, new Score(0).arms(0, both(-.6, .05, -.1), null).arms(LIFTED, both(-2.45, .15, -.6), Ease.SMOOTH).arms(AWAKENED, both(-2.45, .15, -.6), Ease.SMOOTH).arms(AWAKENED + 2, both(-.3, 0, 1.2), Ease.SNAP)
                .hands(0, OPEN.by(.1, -.1, 0), OPEN.by(.1, -.1, 0), null).hands(LIFTED, new FirstHand(.82F, -.1F, -.3F, -160, 10, 0), new FirstHand(.82F, -.1F, -.3F, -160, 10, 0), Ease.SMOOTH)
                .hands(AWAKENED, new FirstHand(.82F, -.1F, -.3F, -160, 10, 0), new FirstHand(.82F, -.1F, -.3F, -160, 10, 0), Ease.SMOOTH).hands(AWAKENED + 2, new FirstHand(.8F, -.75F, -.3F, -40, -40, 0), new FirstHand(.8F, -.75F, -.3F, -40, -40, 0), Ease.SNAP));
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, 0);
        alive(pose, age, ageInTicks, main, true, inward);
        alive(pose, age, ageInTicks, off, false, -inward);
        model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
    }

    /** What the hands do besides: fingers on strings, a beckon, a flap. {@code in} is toward the middle for this arm. */
    private static void alive(ArmPose pose, float age, float time, ModelPart arm, boolean main, float in) {
        switch (pose) {
            case MIND_DEEP, TELE_READ -> { if (main) arm.xRot += Mth.sin(time * 2.1F) * .018F; }
            case TELE_LISTEN -> arm.xRot += Mth.sin(time * .3F) * .02F * (main ? 1 : -1);
            case MIND_ARMS_LENGTH, TELE_PUPPET -> arm.xRot += string(age, main) * .3F * Beats.settled(age, 2);
            case MIND_WINGS -> arm.zRot += -in * (float) Beats.wave(age, 5, .3) * Beats.settled(age, 1.5F) * (1 - Beats.between(age, 11, 14));
            case MIND_BECKON -> { if (main) arm.xRot -= .3F * beckon(age); }
            case MIND_SPRINKLE -> { if (main) { arm.yRot += Mth.sin(age * 2.6F) * .12F * Beats.settled(age, 1) * (1 - Beats.between(age, 9, 11)); arm.xRot += Mth.sin(age * 5.2F) * .04F; } }
            case MIND_NOISE -> arm.xRot += Mth.sin(time * 1.7F + (main ? 0 : 1.6F)) * .04F;
            case TELE_WEAVE -> { float turn = age * .45F + (main ? 0 : Mth.PI); arm.xRot += Mth.sin(turn) * .18F; arm.yRot += in * Mth.cos(turn) * .18F; }
            case TELE_PERSUADE, MIND_OFFER -> { if (main) arm.xRot += Mth.sin(time * .2F) * .035F; }
            case TELE_AWAKEN -> arm.xRot += Mth.sin(age * 2.3F) * .04F * (age < AWAKENED ? Beats.between(age, 0, AWAKENED) : 0) * (main ? 1 : -1);
            default -> { }
        }
    }
    /** How far up this hand's strings are, -1 to 1: one hand and then the other, as it walks. */
    private static float string(float age, boolean main) { return Mth.sin(age * Mth.TWO_PI / (STEP * 2) + (main ? 0 : Mth.PI)); }
    /** Come on: twice, and then once more for whoever wasn't looking. */
    private static float beckon(float age) { return Math.max(0, Mth.sin((age - 3) * Mth.TWO_PI / 4)) * Beats.between(age, 3, 4) * (1 - Beats.between(age, 14, 15)); }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double out = 0, up = 0, turn = 0;
        switch (pose) {
            case MIND_DEEP, TELE_READ -> { if (main) up = Mth.sin(time * 2.1F) * .004F; }
            case TELE_LISTEN -> up = Mth.sin(time * .3F) * .005F;
            case MIND_ARMS_LENGTH, TELE_PUPPET -> { up = -string(age, main) * .05F * Beats.settled(age, 2); turn = -string(age, main) * 8; }
            case MIND_WINGS -> up = Beats.wave(age, 5, .06) * Beats.settled(age, 1.5F) * (1 - Beats.between(age, 11, 14));
            case MIND_BECKON -> { if (main) { up = .05 * beckon(age); turn = 24 * beckon(age); } }
            case MIND_SPRINKLE -> { if (main) out = Mth.sin(age * 2.6F) * .03F * (1 - Beats.between(age, 9, 11)); }
            case MIND_NOISE -> up = Mth.sin(time * 1.7F + (main ? 0 : 1.6F)) * .008F;
            case TELE_WEAVE -> { float round = age * .45F + (main ? 0 : Mth.PI); out = Mth.cos(round) * .05F; up = Mth.sin(round) * .05F; }
            case TELE_PERSUADE, MIND_OFFER -> { if (main) up = Mth.sin(time * .2F) * .006F; }
            case TELE_AWAKEN -> { if (age < AWAKENED) out = up = Mth.sin(time * 3.7F) * .01F * Beats.between(age, 0, AWAKENED); }
            default -> { }
        }
        (main ? h.main() : h.off()).by(out, up, 0).turned(turn, 0).apply(stack, side);
    }
}
