package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.telekinesis.KineticGeometry;
import com.jayptucker.heroesevolved.telekinesis.KineticMotion;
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
import static com.jayptucker.heroesevolved.telekinesis.KineticMotion.*;

/**
 * Telekinesis's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). Their hands are the small version of what the far ones are doing: one arm out and
 * quite loose, and the other one hanging. Only a real weight brings the second one up. When they fight, both of them are in their pockets, and in your
 * own view that means you can't see either of them. The timing is {@link KineticMotion}'s.
 */
public final class KineticPoses {
    private KineticPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    /** Hanging, and quite at home there; and both put away. */
    private static final Arms EASY = arms(-.06, 0, .08, .04, 0, .1), POCKETS = both(-.24, .34, .1);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP, UP = FirstHand.UP, TOGETHER = FirstHand.TOGETHER;
    /** An arm out, and loose; the same, with whatever it is drawn in. A palm turned up. Under something, and over the top of it. */
    private static final FirstHand REACH = AHEAD.by(.02, -.02, -.04), TOOK = OPEN.by(.02, -.04, .05).turned(6, -2), PALM_UP = AHEAD.by(.03, -.06, -.03).turned(-10, 0), UNDER = OPEN.by(.02, -.1, -.02).turned(16, 0), OVER = RAISED.by(-.06, .06, 0);

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // ---- The reach
        score(FAR_NOTHING, 0).arms(0, both(-.3, .1, .1), null).arms(2, arms(-.95, -.55, .5, -.75, -.6, .5), Ease.SNAP).arms(8, arms(-.88, -.55, .5, -.7, -.6, .5), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, OPEN.by(.1, 0, 0).turned(-12, -14), OPEN.by(.12, -.03, .02).turned(-12, -14), Ease.SNAP).hands(8, OPEN.by(.1, -.02, 0).turned(-12, -14), OPEN.by(.12, -.05, .02).turned(-12, -14), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(FAR_TAKE, 1).arms(0, arms(-1.3, -.08, .06, .05, 0, .12), null).arms(OUT, arms(-1.54, -.04, .05, .06, 0, .14), Ease.SNAP).arms(SHUT, arms(-1.56, 0, .02, .06, 0, .14), Ease.SMOOTH).arms(HAD, arms(-1.12, .28, 0, .04, 0, .12), Ease.SNAP).arms(8, arms(-1.05, .3, 0, .04, 0, .12), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(OUT, REACH.by(0, .02, -.06), LOW, Ease.SNAP).hands(SHUT, REACH.by(-.01, .02, -.07), LOW, Ease.SMOOTH).hands(HAD, TOOK, LOW, Ease.SNAP).hands(8, TOOK.by(0, -.01, .01), LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(FAR_USE, .8).arms(0, arms(-1.5, .3, 0, .04, 0, .1), null).arms(2.5F, arms(-1.3, -.42, .12, .1, 0, .12), Ease.SNAP).arms(5, arms(-1.2, -.46, .14, .1, 0, .12), Ease.SMOOTH).arms(12, arms(-.75, .05, .08, .04, 0, .1), Ease.SMOOTH)
                .hands(0, AHEAD.by(-.04, .07, 0).turned(8, 6), LOW, null).hands(2.5F, OPEN.by(.1, -.02, -.06).turned(-4, -16), LOW, Ease.SNAP).hands(5, OPEN.by(.12, -.04, -.04).turned(-4, -18), LOW, Ease.SMOOTH).hands(12, OPEN.by(.06, -.12, .04).turned(8, 0), LOW, Ease.SMOOTH);
        score(FAR_OFFER, .8).arms(0, arms(-.7, .3, .02, .04, 0, .1), null).arms(4, arms(-1.42, -.04, .06, .04, 0, .12), Ease.SMOOTH).arms(10, arms(-1.36, -.06, .08, .04, 0, .12), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(.06, -.02, 0), LOW, null).hands(4, PALM_UP, LOW, Ease.SMOOTH).hands(10, PALM_UP.by(.01, -.01, .01), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(FAR_PUT, .5).arms(0, arms(-1.4, 0, .05, .04, 0, .1), null).arms(6, arms(-.72, .06, .08, .12, 0, .2), Ease.SMOOTH).arms(9, arms(-.66, 0, .14, .12, 0, .2), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, REACH, LOW, null).hands(6, OPEN.by(-.02, -.14, -.05).turned(24, 0), LOW, Ease.SMOOTH).hands(9, OPEN.by(.02, -.15, -.03).turned(24, -4), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // Up, and shut, on the wrist of somebody who isn't there.
        score(FAR_ARM, 1).arms(0, arms(-1.7, -.2, .14, .1, 0, .2), null).arms(2, arms(-1.88, -.06, .08, .14, 0, .3), Ease.SNAP).arms(8, arms(-1.84, -.06, .08, .12, 0, .26), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, .04, 0), LOW, null).hands(2, RAISED.by(-.07, -.04, -.08).turned(-14, 6), LOW, Ease.SNAP).hands(8, RAISED.by(-.07, -.05, -.07).turned(-14, 6), LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Two fingers out behind, and then it's round in front.
        score(FAR_PASSING, 0).arms(0, arms(-.5, -.5, .5, .3, 0, .12), null).arms(3, arms(.55, -.3, .55, -.35, 0, .12), Ease.SNAP).arms(7, arms(.5, -.2, .5, -.3, 0, .12), Ease.SMOOTH).arms(12, arms(-1.3, .1, .05, .3, 0, .12), Ease.DRIVE).arms(17, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.14, -.04, 0), LOW, null).hands(3, WIDE.by(.04, -.02, .06), LOW, Ease.SNAP).hands(7, WIDE.by(.04, -.04, .06), LOW, Ease.SMOOTH).hands(12, TOOK.by(0, .02, -.04), LOW, Ease.DRIVE).hands(17, LOW, LOW, Ease.SMOOTH);
        score(FAR_FINGER, 1).arms(0, arms(-1.2, .16, 0, .04, 0, .1), null).arms(3, arms(-1.56, .02, 0, .06, 0, .12), Ease.SNAP).arms(6, arms(-1.42, .06, 0, .04, 0, .1), Ease.SMOOTH).arms(8, arms(-1.4, .06, 0, .04, 0, .1), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(-.02, -.06, .04), LOW, null).hands(3, REACH.by(-.02, .03, -.1), LOW, Ease.SNAP).hands(6, REACH.by(-.01, 0, -.02), LOW, Ease.SMOOTH).hands(8, REACH.by(-.01, 0, -.02), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // A finger held back by a thumb, and then not.
        score(FAR_ONE_FINGER, 1).arms(0, arms(-1.6, .14, -.02, .04, 0, .1), null).arms(1, arms(-1.62, .14, -.02, .04, 0, .1), Ease.SMOOTH).arms(2.2F, arms(-1.78, -.04, .04, .04, 0, .1), Ease.SNAP).arms(6, arms(-1.6, 0, .04, .04, 0, .1), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, REACH.by(-.04, .04, -.04), LOW, null).hands(1, REACH.by(-.04, .04, -.04), LOW, Ease.SMOOTH).hands(2.2F, REACH.by(.01, .1, -.03).turned(12, -4), LOW, Ease.SNAP).hands(6, REACH.by(.01, .04, 0), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(FAR_PIN, 1).arms(0, arms(-1.3, .06, .02, .04, 0, .1), null).arms(4, arms(-1.5, .02, .02, .06, 0, .12), Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(4, REACH.by(-.02, .01, -.05), LOW, Ease.SMOOTH);
        // Two fingers, behind their own back, and they're looking at the sky.
        score(FAR_PICKPOCKET, 0).arms(0, EASY, null).arms(3, arms(.5, -.42, .1, -.05, 0, .1), Ease.SMOOTH).arms(8, arms(.56, -.5, .08, -.05, 0, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, GONE, LOW, Ease.SMOOTH).hands(8, GONE, LOW, Ease.SMOOTH).hands(11, CHEST.by(.06, .02, 0), LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(FAR_LEAVE, .8).arms(0, arms(-1.2, 0, .05, .04, 0, .1), null).arms(3, arms(-1.45, -.02, .05, .04, 0, .12), Ease.SMOOTH).arms(6, arms(-1.42, -.08, .1, .04, 0, .12), Ease.SMOOTH).arms(9, arms(-.85, -.4, .4, .04, 0, .1), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(3, REACH.by(0, 0, -.06), LOW, Ease.SMOOTH).hands(6, PALM_UP.by(.02, .02, -.03), LOW, Ease.SMOOTH).hands(9, OPEN.by(.14, -.06, .02).turned(-8, -16), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(FAR_LEND, .8).arms(0, arms(-.9, .7, 0, .04, 0, .1), null).arms(5, arms(-1.5, -.06, .06, .04, 0, .14), Ease.SMOOTH).arms(12, arms(-1.42, -.1, .1, .04, 0, .14), Ease.SMOOTH).arms(17, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(5, PALM_UP.by(0, .02, -.05), LOW, Ease.SMOOTH).hands(12, PALM_UP.by(.02, 0, -.03), LOW, Ease.SMOOTH).hands(17, LOW, LOW, Ease.SMOOTH);
        score(FAR_HIGH_FIVE, 0).arms(0, arms(-1.6, -.3, .2, .04, 0, .1), null).arms(2, arms(-2.5, .02, -.02, .16, 0, .24), Ease.SNAP).arms(4, arms(-2.4, -.06, .04, .14, 0, .2), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.06, .06, .02), LOW, null).hands(2, RAISED.by(-.1, .06, -.1).turned(-18, 6), LOW, Ease.SNAP).hands(4, RAISED.by(-.06, .06, -.02), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(FAR_RABBIT, .4).arms(0, both(-.8, .2, .1), null).arms(5, arms(-1.42, .5, 0, -1.34, .56, 0), Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(5, TOGETHER.by(0, .02, -.02), TOGETHER.by(-.02, -.05, .02), Ease.SMOOTH);

        // ---- The weight
        SCORES.put(FAR_BOTH, new Score(.7).arms(0, both(-1.45, .02, .04), null).arms(BRACED, arms(-1.12, .06, .14, -1.05, .06, .14), Ease.SMOOTH).hands(0, AHEAD.by(.03, .02, -.04), AHEAD.by(.03, .01, -.04), null).hands(BRACED, UNDER, UNDER.by(0, -.02, 0), Ease.SMOOTH));
        SCORES.put(FAR_LEAN, new Score(1).arms(0, both(-1.4, .06, .02), null).arms(4, both(-1.62, .1, .02), Ease.SMOOTH).hands(0, OPEN, OPEN, null).hands(4, AHEAD.by(-.03, .02, -.1), AHEAD.by(-.03, 0, -.09), Ease.SMOOTH));
        SCORES.put(FAR_PLOUGH, new Score(.6).arms(0, arms(-1.2, .1, .02, -.5, .3, .02), null).arms(3, arms(-1.62, .02, .02, -1.0, .6, 0), Ease.SMOOTH).hands(0, OPEN, CHEST, null).hands(3, AHEAD.by(-.02, .02, -.08), CHEST.by(-.02, .06, -.06), Ease.SMOOTH));
        SCORES.put(FAR_HAUL, new Score(1).arms(0, arms(-1.62, -.02, .04, .2, 0, .2), null).arms(4, arms(-1.72, .06, .02, .45, 0, .25), Ease.SMOOTH).hands(0, AHEAD.by(0, .02, -.06), LOW, null).hands(4, AHEAD.by(-.01, .05, -.1), GONE, Ease.SMOOTH));
        SCORES.put(FAR_HANG, new Score(0).arms(0, arms(-2.6, .02, -.05, .1, 0, .2), null).arms(5, arms(-2.94, .04, -.04, .12, 0, .16), Ease.SMOOTH).hands(0, RAISED, LOW, null).hands(5, RAISED.by(-.04, .1, .04).turned(10, 4), LOW, Ease.SMOOTH));
        // Round nobody, and drawn in.
        SCORES.put(FAR_ROUND_UP, new Score(.4).arms(0, both(-1.3, -.7, .3), null).arms(6, arms(-1.24, .34, .06, -1.14, .36, .06), Ease.DRIVE).hands(0, OPEN.by(.24, 0, 0).turned(0, -20), OPEN.by(.24, 0, 0).turned(0, -20), null).hands(6, OPEN.by(-.06, -.04, -.04).turned(4, 8), OPEN.by(-.06, -.08, -.02).turned(4, 8), Ease.DRIVE));
        SCORES.put(FAR_SKYFALL, new Score(0).arms(0, arms(-1.2, 0, .05, .1, 0, .2), null).arms(KineticGeometry.SKYFALL_HAUL, arms(-2.72, .08, -.04, .3, 0, .42), Ease.SMOOTH).arms(KineticGeometry.SKYFALL_HAUL + 6, arms(-2.85, .08, -.06, .32, 0, .45), Ease.SMOOTH)
                .hands(0, UNDER, LOW, null).hands(KineticGeometry.SKYFALL_HAUL, RAISED.by(-.04, .1, 0), LOW, Ease.SMOOTH).hands(KineticGeometry.SKYFALL_HAUL + 6, RAISED.by(-.04, .12, 0), LOW, Ease.SMOOTH));
        score(FAR_UP_YOU_GET, 0).arms(0, both(-.62, .05, .1), null).arms(1, both(-.6, .05, .12), Ease.SMOOTH).arms(6, arms(-1.98, -.1, .1, -1.9, -.1, .12), Ease.DRIVE).arms(13, arms(-1.92, -.12, .12, -1.84, -.12, .14), Ease.SMOOTH).arms(22, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(0, -.26, 0).turned(22, 0), OPEN.by(0, -.27, 0).turned(22, 0), null).hands(1, OPEN.by(0, -.26, 0).turned(22, 0), OPEN.by(0, -.27, 0).turned(22, 0), Ease.SMOOTH).hands(6, RAISED.by(.02, .02, -.02), RAISED.by(.03, 0, 0), Ease.DRIVE).hands(13, RAISED.by(.03, .01, -.01), RAISED.by(.04, -.02, 0), Ease.SMOOTH).hands(22, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FAR_WEIGHTLESS, new Score(0).arms(0, both(-.55, .02, .14), null).arms(10, arms(-1.35, -.35, .22, -1.25, -.35, .22), Ease.SMOOTH).hands(0, OPEN.by(0, -.24, 0).turned(20, 0), OPEN.by(0, -.25, 0).turned(20, 0), null).hands(10, OPEN.by(.1, .02, 0).turned(-10, -10), OPEN.by(.11, -.01, .01).turned(-10, -10), Ease.SMOOTH));
        // Stick 'em up: they show everybody how.
        score(FAR_HANDS_UP_ALL, 0).arms(0, both(-1.1, 0, .1), null).arms(3, arms(-2.55, -.12, -.2, -2.5, -.12, -.22), Ease.SNAP).arms(16, arms(-2.45, -.12, -.24, -2.4, -.12, -.26), Ease.SMOOTH).arms(22, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(3, RAISED.by(.05, .06, -.04), RAISED.by(.05, .04, -.03), Ease.SNAP).hands(16, RAISED.by(.05, .04, -.03), RAISED.by(.05, .02, -.02), Ease.SMOOTH).hands(22, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FAR_HANDS_UP, new Score(0).arms(0, both(-1.6, -.2, .2), null).arms(3, arms(-2.92, 0, -.24, -2.86, 0, -.26), Ease.SNAP).hands(0, OPEN, OPEN, null).hands(3, RAISED.by(.06, .1, 0), RAISED.by(.06, .08, 0), Ease.SNAP));
        // The off hand's out at the fork; the other one's drawn right back by their ear.
        SCORES.put(FAR_STRETCH, new Score(1).arms(0, arms(-1.45, .2, 0, -1.5, -.04, .02), null).arms(8, arms(-1.2, -.95, .55, -1.57, .3, .02), Ease.SMOOTH).hands(0, AHEAD, AHEAD, null).hands(8, RAISED.by(.05, -.08, .02).turned(-12, -6), AHEAD.by(-.04, .02, -.08), Ease.SMOOTH));
        SCORES.put(FAR_SWING, new Score(0).arms(0, both(-1.2, .2, .02), null).arms(6, both(-1.5, .28, 0), Ease.SMOOTH).hands(0, TOGETHER, TOGETHER, null).hands(6, TOGETHER.by(-.03, .02, -.08), TOGETHER.by(-.03, 0, -.06), Ease.SMOOTH));

        // ---- The let go
        score(FAR_THROW, .8).arms(0, arms(.55, 0, .2, -.3, .1, .1), null).arms(AWAY, arms(-1.62, 0, .06, .4, 0, .16), Ease.DRIVE).arms(ELSEWHERE, arms(-1.3, -.2, .16, .2, 0, .14), Ease.SMOOTH).arms(9, arms(-1.1, -.24, .18, .12, 0, .12), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, HIP.by(.08, -.12, .08), LOW, null).hands(AWAY, AHEAD.by(0, .06, -.12), GONE, Ease.DRIVE).hands(ELSEWHERE, PALM_UP.by(.08, 0, 0), LOW, Ease.SMOOTH).hands(9, PALM_UP.by(.1, -.05, .03), LOW, Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // Both of them from down by the hip, and over.
        score(FAR_HEAVE, .5).arms(0, arms(-.35, -.55, .3, -.6, .8, 0), null).arms(.6F, arms(-.3, -.6, .3, -.6, .85, 0), Ease.SMOOTH).arms(2.6F, arms(-1.85, .02, .04, -1.75, .02, .06), Ease.DRIVE).arms(6, arms(-1.7, .3, .02, -1.5, -.3, .2), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, HIP.by(.1, -.02, .04), CHEST.by(-.1, -.1, 0), null).hands(.6F, HIP.by(.12, -.03, .06), CHEST.by(-.1, -.12, .02), Ease.SMOOTH).hands(2.6F, AHEAD.by(.02, .1, -.12), AHEAD.by(.02, .08, -.1), Ease.DRIVE).hands(6, AHEAD.by(-.02, .02, -.04), OPEN.by(.08, -.02, 0), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(FAR_PALM, 1).arms(0, arms(-1.6, 0, .02, .5, 0, .16), null).arms(1, arms(-1.6, 0, .02, .5, 0, .16), Ease.SMOOTH).arms(3.4F, arms(-1.78, .02, .04, .3, 0, .14), Ease.SNAP).arms(6, arms(-1.55, .02, .04, .2, 0, .12), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(0, .02, -.1), GONE, null).hands(1, AHEAD.by(0, .02, -.1), GONE, Ease.SMOOTH).hands(3.4F, FirstHand.KICKED.by(0, .02, 0), LOW, Ease.SNAP).hands(6, AHEAD.by(.01, 0, 0), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(FAR_SLAP_ASIDE, .4).arms(0, arms(-1.35, .85, 0, .1, 0, .14), null).arms(1.6F, arms(-1.42, -.75, .16, .2, 0, .3), Ease.SNAP).arms(5, arms(-1.3, -.85, .2, .18, 0, .28), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.08, .08, -.02), LOW, null).hands(1.6F, OPEN.by(.18, .04, -.06).turned(0, -22), LOW, Ease.SNAP).hands(5, OPEN.by(.22, .02, -.02).turned(0, -26), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // Whoever it is, by the ankles, off one shoulder and right through.
        score(FAR_CLUB, .2).arms(0, arms(-1.6, -.9, .4, -1.5, .9, 0), null).arms(3, arms(-1.8, -.95, .3, -1.7, .95, 0), Ease.SMOOTH).arms(KineticGeometry.CLUB_HIT, arms(-1.35, .55, .02, -1.3, -.5, .2), Ease.DRIVE).arms(9, arms(-1.1, .75, .02, -1.05, -.6, .3), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.14, .1, .04), AHEAD.by(-.14, .1, 0), null).hands(3, RAISED.by(.08, -.02, .04), AHEAD.by(-.16, .14, .02), Ease.SMOOTH).hands(KineticGeometry.CLUB_HIT, AHEAD.by(-.12, 0, -.08), OPEN.by(.1, -.02, -.04), Ease.DRIVE).hands(9, AHEAD.by(-.16, -.1, 0), OPEN.by(.18, -.08, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        // Level with the shoulders, and well apart; and then not.
        SCORES.put(FAR_CLAP_OPEN, new Score(0).arms(0, both(-.9, -.4, .5), null).arms(5, arms(-1.3, -1.0, .3, -1.25, -1.0, .3), Ease.SMOOTH).hands(0, OPEN.by(.1, -.1, 0), OPEN.by(.1, -.1, 0), null).hands(5, OPEN.by(.26, .04, .02).turned(-2, -24), OPEN.by(.26, .03, .02).turned(-2, -24), Ease.SMOOTH));
        claps(score(FAR_CLAP, 0), 0); claps(score(FAR_ENCORE, 0), .12);
        score(FAR_OVERHEAD, 0).arms(0, both(-1.4, -.8, .4), null).arms(KineticGeometry.CLAP_HIT - 1.5F, both(-2.6, -.2, -.75), Ease.SMOOTH).arms(KineticGeometry.CLAP_HIT, both(-3.02, .02, .22), Ease.SNAP).arms(9, both(-2.95, .02, .18), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.2, 0, 0), OPEN.by(.2, 0, 0), null).hands(KineticGeometry.CLAP_HIT - 1.5F, RAISED.by(.18, .08, 0), RAISED.by(.18, .08, 0), Ease.SMOOTH).hands(KineticGeometry.CLAP_HIT, RAISED.by(-.16, .14, -.06).turned(-10, 10), RAISED.by(-.16, .14, -.06).turned(-10, 10), Ease.SNAP)
                .hands(9, RAISED.by(-.14, .12, -.05).turned(-10, 10), RAISED.by(-.14, .12, -.05).turned(-10, 10), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        // Wide and low, and in, the way you'd bring in a tablecloth with everything still on it.
        score(FAR_SWEEP, 0).arms(0, both(-.95, -1.15, .5), null).arms(KineticGeometry.SWEEPS, arms(-1.05, .3, .06, -1.0, .32, .06), Ease.SMOOTH).arms(KineticGeometry.SWEEPS + 7, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.28, -.1, .02).turned(6, -26), OPEN.by(.28, -.1, .02).turned(6, -26), null).hands(KineticGeometry.SWEEPS, OPEN.by(-.06, -.08, -.04).turned(8, 8), OPEN.by(-.06, -.1, -.02).turned(8, 8), Ease.SMOOTH).hands(KineticGeometry.SWEEPS + 7, LOW, LOW, Ease.SMOOTH);
        score(FAR_PULL, .8).arms(0, arms(-1.57, .02, .02, -.8, .4, 0), null).arms(3.4F, arms(-.7, .5, .05, -1.57, .02, .02), Ease.SNAP).arms(6.4F, arms(-1.2, .2, .04, -.55, .5, .1), Ease.SNAP).arms(8, arms(-1.1, .25, .04, -.5, .5, .1), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(0, .02, -.08), CHEST, null).hands(3.4F, CHEST.by(.02, -.02, .04), AHEAD.by(0, .02, -.08), Ease.SNAP).hands(6.4F, OPEN.by(0, 0, -.02), CHEST.by(.02, -.04, .05), Ease.SNAP).hands(8, OPEN.by(0, -.02, 0), CHEST.by(.02, -.05, .05), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        // Flat between two palms, over their own forehead; and turned out of whoever's hand it was in.
        score(FAR_BLADE, .3).arms(0, both(-1.8, -.35, .1), null).arms(2, both(-2.02, .36, .02), Ease.SNAP).arms(8, both(-1.96, .36, .02), Ease.SMOOTH).arms(11, arms(-1.4, .1, .06, -1.25, .75, 0), Ease.SNAP).arms(17, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.12, .08, 0), OPEN.by(.12, .08, 0), null).hands(2, TOGETHER.by(-.04, .16, -.02).turned(12, 4), TOGETHER.by(-.04, .16, -.02).turned(12, 4), Ease.SNAP).hands(8, TOGETHER.by(-.04, .15, -.01).turned(12, 4), TOGETHER.by(-.04, .15, -.01).turned(12, 4), Ease.SMOOTH)
                .hands(11, OPEN.by(.12, 0, 0), CHEST.by(-.1, .02, 0), Ease.SNAP).hands(17, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FAR_CATCH, new Score(1).arms(0, arms(-1.3, .1, .04, .04, 0, .1), null).arms(3, arms(-1.72, .02, .05, .05, 0, .12), Ease.SMOOTH).hands(0, OPEN, LOW, null).hands(3, AHEAD.by(.05, .05, -.02).turned(8, -2), LOW, Ease.SMOOTH));
        // Off to the side, like somebody carrying a tray through a crowd.
        SCORES.put(FAR_CATCH_RUN, new Score(0).arms(0, arms(-1.2, -.4, .2, .2, 0, .12), null).arms(3, arms(-1.55, -.75, .2, .3, 0, .14), Ease.SMOOTH).hands(0, OPEN.by(.06, 0, 0), LOW, null).hands(3, OPEN.by(.14, .1, 0).turned(0, -12), LOW, Ease.SMOOTH));
        score(FAR_SEND, 1).arms(0, arms(-1.5, .8, 0, .04, 0, .1), null).arms(2, arms(-1.57, -.1, .06, .3, 0, .16), Ease.SNAP).arms(7, arms(-1.2, -.3, .16, .1, 0, .12), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.04, .1, 0), LOW, null).hands(2, AHEAD.by(.03, .04, -.12), GONE, Ease.SNAP).hands(7, PALM_UP.by(.09, -.02, .02), LOW, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Off the back of two fingers.
        score(FAR_SEND_BACK, 1).arms(0, arms(-1.9, .5, -.1, .04, 0, .1), null).arms(1.8F, arms(-1.5, -.24, .08, .04, 0, .14), Ease.SNAP).arms(6, arms(-1.15, -.3, .12, .04, 0, .12), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(-.16, -.02, -.04), LOW, null).hands(1.8F, OPEN.by(.05, .05, -.14).turned(0, -10), LOW, Ease.SNAP).hands(6, OPEN.by(.1, -.04, -.02).turned(0, -12), LOW, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(FAR_DROP, .5).arms(0, arms(-1.6, .02, .04, .04, 0, .1), null).arms(2, arms(-1.05, 0, .1, .04, 0, .1), Ease.SNAP).arms(6, arms(-.9, 0, .12, .04, 0, .1), Ease.SMOOTH).arms(11, EASY, Ease.SMOOTH)
                .hands(0, AHEAD.by(.04, .04, 0), LOW, null).hands(2, OPEN.by(0, -.1, -.02).turned(22, 0), LOW, Ease.SNAP).hands(6, OPEN.by(0, -.13, 0).turned(22, 0), LOW, Ease.SMOOTH).hands(11, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FAR_JUGGLE, new Score(0).arms(0, both(-1.0, .1, .1), null).arms(3, both(-1.2, .06, .14), Ease.SMOOTH).hands(0, OPEN.by(0, -.1, 0), OPEN.by(0, -.1, 0), null).hands(3, OPEN.by(0, -.06, 0).turned(6, 0), OPEN.by(0, -.06, 0).turned(6, 0), Ease.SMOOTH));
        SCORES.put(FAR_ALL_OF_IT, new Score(1).arms(0, both(-1.2, .1, .1), null).arms(2, both(-1.5, .02, .05), Ease.SNAP).hands(0, OPEN, OPEN, null).hands(2, AHEAD.by(.04, 0, -.02), AHEAD.by(.04, 0, -.02), Ease.SNAP));
        score(FAR_ROW, 0).arms(0, both(-1.2, -.9, .3), null).arms(5, both(-1.25, .2, .04), Ease.SMOOTH).arms(14, arms(-1.3, .5, .02, -.3, .1, .1), Ease.SMOOTH).arms(26, arms(-1.3, -.5, .1, -.1, 0, .1), Ease.SMOOTH).arms(34, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.22, 0, 0).turned(0, -20), OPEN.by(.22, 0, 0).turned(0, -20), null).hands(5, OPEN.by(-.04, 0, -.03), OPEN.by(-.04, -.02, -.02), Ease.SMOOTH).hands(14, AHEAD.by(-.12, 0, -.03).turned(10, 6), LOW, Ease.SMOOTH).hands(26, OPEN.by(.14, .02, -.02).turned(10, -14), LOW, Ease.SMOOTH).hands(34, LOW, LOW, Ease.SMOOTH);
        score(FAR_SPIKE, .2).arms(0, arms(-3.0, .05, -.04, -2.6, .1, -.1), null).arms(.5F, arms(-3.05, .05, -.04, -2.6, .1, -.1), Ease.SMOOTH).arms(2, arms(-.62, .12, .04, .5, 0, .24), Ease.DRIVE).arms(5, arms(-.55, .14, .04, .5, 0, .24), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OVER, OVER.by(.08, 0, 0), null).hands(.5F, OVER.by(0, .03, 0), OVER.by(.08, .02, 0), Ease.SMOOTH).hands(2, OPEN.by(-.06, -.12, -.06).turned(22, 4), GONE, Ease.DRIVE).hands(5, OPEN.by(-.06, -.14, -.05).turned(22, 4), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Up and over with one; and the other's already out for them.
        score(FAR_CATCH_ME, 0).arms(0, arms(-.2, -.2, .3, -.6, .1, .1), null).arms(3, arms(-2.3, .05, .02, -.5, 0, .3), Ease.DRIVE).arms(7, arms(-1.8, -.1, .1, -1.0, 0, .2), Ease.SMOOTH).arms(12, arms(-.9, .1, .1, -1.35, .12, .06), Ease.SMOOTH).arms(24, arms(-.8, .1, .1, -1.3, .12, .06), Ease.SMOOTH)
                .hands(0, HIP.by(.06, -.12, .06), OPEN.by(0, -.14, 0), null).hands(3, RAISED.by(-.04, .1, -.08), LOW, Ease.DRIVE).hands(7, RAISED.by(0, 0, -.02), OPEN.by(.04, -.1, 0), Ease.SMOOTH).hands(12, OPEN.by(.02, -.12, 0), PALM_UP, Ease.SMOOTH).hands(24, OPEN.by(.02, -.13, 0), PALM_UP, Ease.SMOOTH);
        // What somebody looks like who wasn't asked.
        SCORES.put(FAR_THROWN, new Score(0).arms(0, both(-1.6, -.5, .5), null).arms(4, arms(-2.5, -.3, -.5, -1.6, -.9, .5), Ease.SMOOTH).hands(0, OPEN.by(.1, 0, 0), OPEN.by(.1, 0, 0), null).hands(4, RAISED.by(.12, .04, 0), OPEN.by(.2, .02, 0).turned(0, -18), Ease.SMOOTH));

        // ---- Getting about
        score(FAR_JUMP, 0).arms(0, both(.5, 0, .2), null).arms(2, arms(-.35, -.2, .75, -.25, -.2, .8), Ease.SNAP).arms(8, both(-.1, 0, .5), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, GONE, GONE, null).hands(2, WIDE.by(-.08, .06, 0), WIDE.by(-.08, .05, 0), Ease.SNAP).hands(8, WIDE.by(-.04, -.06, 0), WIDE.by(-.04, -.06, 0), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        // Shoved in the back, and quite used to it.
        score(FAR_STEP, 0).arms(0, both(.35, 0, .2), null).arms(3, arms(.55, 0, .3, .5, 0, .34), Ease.SNAP).arms(8, both(.3, 0, .2), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, GONE, GONE, Ease.SNAP).hands(8, GONE, GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FAR_LEVITATE, new Score(0).arms(0, both(-.4, 0, .3), null).arms(6, arms(-.72, .55, .06, .5, -.1, .16), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(6, CHEST.by(-.02, -.12, 0), LOW, Ease.SMOOTH));
        // Behind their head, the pair of them.
        SCORES.put(FAR_SIT, new Score(0).arms(0, both(-1.2, 0, .2), null).arms(5, both(-2.75, .18, -.62), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(5, GONE, GONE, Ease.SMOOTH));

        // ---- The pocket
        SCORES.put(FAR_SLAP, pocketed()); SCORES.put(FAR_SLAP_TWO, pocketed()); SCORES.put(FAR_FLICK, pocketed()); SCORES.put(FAR_FEET, pocketed()); SCORES.put(FAR_ARMS_LENGTH, pocketed());
        SCORES.put(FAR_SCRUFF, new Score(0).arms(0, both(-.2, .3, .16), null).arms(2, both(-.12, .3, .26), Ease.SNAP).arms(KineticGeometry.SCRUFF_TICKS + 2, POCKETS, Ease.SMOOTH).hands(0, GONE, GONE, null));

        // ---- Eight, and none
        score(FAR_EIGHT, 0).arms(0, both(-.5, .3, .1), null).arms(3, both(-.7, .5, .02), Ease.SMOOTH).arms(7, arms(-.35, -.3, .72, -.3, -.3, .76), Ease.DRIVE).arms(16, arms(-.3, -.3, .62, -.25, -.3, .66), Ease.SMOOTH).arms(25, both(-.1, 0, .3), Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(3, CHEST.by(-.04, .02, 0), CHEST.by(-.04, 0, 0), Ease.SMOOTH).hands(7, WIDE.by(-.1, .1, 0), WIDE.by(-.1, .1, 0), Ease.DRIVE).hands(16, WIDE.by(-.08, .06, 0), WIDE.by(-.08, .06, 0), Ease.SMOOTH).hands(25, LOW, LOW, Ease.SMOOTH);
        // They're his and he can't lift them. One's got as far as his nose.
        SCORES.put(FAR_LIMP, new Score(0).arms(0, both(-.2, 0, .1), null).arms(8, arms(-.5, .04, .02, -.42, .04, .02), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(8, LOW.by(-.08, -.04, 0), LOW.by(-.06, -.06, 0), Ease.SMOOTH));

        // ---- The supers
        SCORES.put(FAR_WRECK_LIFT, new Score(.3).arms(0, arms(-1.5, 0, .04, -.3, .1, .1), null).arms(3, arms(-1.5, .04, .02, -.35, .1, .12), Ease.SMOOTH).arms(12, arms(-2.55, .06, 0, -.7, -.3, .4), Ease.SMOOTH)
                .hands(0, REACH, LOW, null).hands(3, REACH.by(0, 0, -.05), LOW, Ease.SMOOTH).hands(12, RAISED.by(-.05, .08, -.04), LOW, Ease.SMOOTH));
        SCORES.put(FAR_WRECK_TEAR, new Score(0).arms(0, arms(-2.5, .06, 0, -.6, -.1, .3), null).arms(3, arms(-2.4, .06, 0, -.55, .1, .2), Ease.SMOOTH).arms(12, arms(-2.5, .06, 0, -2.0, -.35, .2), Ease.DRIVE)
                .hands(0, RAISED.by(-.05, .08, -.04), LOW, null).hands(3, RAISED.by(-.04, .06, -.03), OPEN.by(0, -.2, 0).turned(22, 0), Ease.SMOOTH).hands(12, RAISED.by(-.05, .08, -.04), RAISED.by(.05, .02, -.02), Ease.DRIVE));
        SCORES.put(FAR_WRECK_ACROSS, new Score(0).arms(0, arms(-1.9, -.9, .3, -.5, -.2, .4), null).arms(6, arms(-1.6, .75, .02, .3, 0, .6), Ease.DRIVE).arms(10, arms(-1.45, .9, .02, .3, 0, .55), Ease.SMOOTH)
                .hands(0, OPEN.by(.2, .12, .02).turned(0, -20), LOW, null).hands(6, AHEAD.by(-.16, .08, -.06).turned(4, 10), GONE, Ease.DRIVE).hands(10, AHEAD.by(-.2, .04, -.02).turned(4, 12), GONE, Ease.SMOOTH));
        SCORES.put(FAR_WRECK_BACK, new Score(0).arms(0, arms(-1.5, .9, .02, .3, 0, .5), null).arms(6, arms(-1.65, -1.05, .3, -.4, .2, .3), Ease.DRIVE).arms(10, arms(-1.5, -1.15, .36, -.35, .2, .3), Ease.SMOOTH)
                .hands(0, AHEAD.by(-.18, .06, -.02).turned(4, 12), GONE, null).hands(6, OPEN.by(.22, .1, -.02).turned(0, -24), LOW, Ease.DRIVE).hands(10, OPEN.by(.26, .07, 0).turned(0, -28), LOW, Ease.SMOOTH));
        // Packed, like snow; and up over the top with it.
        SCORES.put(FAR_WRECK_CRUSH, new Score(0).arms(0, both(-1.9, -.8, .2), null).arms(3, arms(-1.75, .42, .02, -1.65, .42, .02), Ease.DRIVE).arms(9, arms(-1.7, .5, .02, -1.55, .5, .02), Ease.SMOOTH).arms(12, both(-2.95, .1, -.02), Ease.DRIVE)
                .hands(0, OPEN.by(.24, .1, 0).turned(0, -20), OPEN.by(.24, .1, 0).turned(0, -20), null).hands(3, TOGETHER.by(-.01, .08, -.04), TOGETHER.by(-.01, .05, -.02), Ease.DRIVE).hands(9, TOGETHER.by(-.04, .08, -.02), TOGETHER.by(-.04, .04, 0), Ease.SMOOTH).hands(12, OVER.by(-.02, .06, 0), OVER.by(-.02, .06, 0), Ease.DRIVE));
        score(FAR_WRECK_DOWN, 0).arms(0, both(-3.0, .1, -.02), null).arms(3.4F, both(-.5, .1, .08), Ease.DRIVE).arms(10, both(-.45, .1, .12), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, OVER, OVER, null).hands(3.4F, OPEN.by(-.04, -.14, -.06).turned(24, 2), OPEN.by(-.04, -.15, -.05).turned(24, 2), Ease.DRIVE).hands(10, OPEN.by(-.03, -.17, -.04).turned(24, 2), OPEN.by(-.03, -.18, -.03).turned(24, 2), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        SCORES.put(FAR_STOP, new Score(.6).arms(0, arms(-1.0, .1, .1, .04, 0, .1), null).arms(3, arms(-1.74, 0, .02, .08, 0, .14), Ease.SNAP).arms(12, arms(-1.62, .02, .04, .05, 0, .12), Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(3, AHEAD.by(.03, .07, -.08).turned(8, 0), LOW, Ease.SNAP).hands(12, AHEAD.by(.05, .03, -.03).turned(8, 0), LOW, Ease.SMOOTH));
        // Something small, in both of them.
        SCORES.put(FAR_CRADLE, new Score(0).arms(0, both(-1.7, -.9, .3), null).arms(14, arms(-1.02, .42, .02, -.94, .44, .02), Ease.SMOOTH)
                .hands(0, OPEN.by(.24, .04, 0).turned(0, -22), OPEN.by(.24, .04, 0).turned(0, -22), null).hands(14, TOGETHER.by(.02, -.08, .02).turned(-6, 2), TOGETHER.by(.02, -.11, .04).turned(-6, 2), Ease.SMOOTH));

        // The first time: a hand raised, palm out, shaking more and more; then both thrown up and wide, holding everything up.
        SCORES.put(KINETIC_AWAKEN, new Score(.6).arms(0, EASY, null).arms(8, arms(-1.77, 0, 0, -.3, 0, .1), Ease.SMOOTH).arms(AWAKENED, arms(-1.77, 0, 0, -.3, 0, .1), Ease.SMOOTH).arms(AWAKENED + 2, both(-2.5, 0, -.55), Ease.SNAP)
                .hands(0, LOW, LOW, null).hands(8, AHEAD.by(.03, .06, -.04), LOW, Ease.SMOOTH).hands(AWAKENED, AHEAD.by(.03, .06, -.04), LOW, Ease.SMOOTH).hands(AWAKENED + 2, RAISED.by(.06, .06, 0), RAISED.by(.06, .06, 0), Ease.SNAP));
    }
    /** Wide, and shut on the tick theirs do. {@code up}: how much higher, the second time. */
    /** Their own hands never leave their pockets. */
    private static Score pocketed() { return new Score(0).arms(0, POCKETS, null).hands(0, GONE, GONE, null); }
    private static void claps(Score s, double up) {
        float hit = KineticGeometry.CLAP_HIT;
        s.arms(0, arms(-1.3 - up, -1.0, .3, -1.25 - up, -1.0, .3), null).arms(hit - 2, both(-1.35 - up, -1.15, .3), Ease.SMOOTH).arms(hit, both(-1.45 - up, .4, .02), Ease.SNAP).arms(hit + 2, both(-1.42 - up, .12, .04), Ease.SMOOTH).arms(hit + 5, both(-1.3 - up, .08, .06), Ease.SMOOTH).arms(KineticGeometry.CLAP + 3, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.26, .04, .02).turned(-2, -24), OPEN.by(.26, .03, .02).turned(-2, -24), null).hands(hit - 2, OPEN.by(.3, .05, .03).turned(-2, -28), OPEN.by(.3, .04, .03).turned(-2, -28), Ease.SMOOTH)
                .hands(hit, TOGETHER.by(-.02, .06 + up * .3, -.04), TOGETHER.by(-.02, .06 + up * .3, -.04), Ease.SNAP).hands(hit + 2, OPEN.by(-.01, .04, -.03), OPEN.by(-.01, .04, -.03), Ease.SMOOTH).hands(hit + 5, OPEN, OPEN, Ease.SMOOTH).hands(KineticGeometry.CLAP + 3, LOW, LOW, Ease.SMOOTH);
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
    /** What the hands do besides: a squeeze, three oranges, a rabbit's ears. {@code in} is toward the middle for this arm. */
    private static void alive(ArmPose pose, float age, float time, ModelPart arm, boolean main, float in) {
        switch (pose) {
            case FAR_BOTH, FAR_ROUND_UP -> arm.xRot += Mth.sin(time * 1.3F + (main ? 0 : 1)) * .025F;
            case FAR_LEAN -> arm.xRot += Beats.wave(age, 18, .07) * (main ? 1 : -1) * Beats.settled(age, 3);
            case FAR_PIN, FAR_CATCH, FAR_CATCH_RUN, FAR_STOP -> { if (main) arm.xRot += Mth.sin(time * .17F) * .035F; }
            case FAR_JUGGLE -> { float up = keeps(age) * (main ? 1 : -1); arm.xRot -= .42F * up; arm.yRot += in * .16F * up; }
            case FAR_ALL_OF_IT -> arm.xRot -= .5F * thrown(age, main) - .1F;
            case FAR_ROW -> { if (main && age > 13 && age < 28) arm.xRot += Math.abs(Mth.sin((age - 14) * .8F)) * .16F; }
            case FAR_RABBIT -> { if (main) arm.xRot -= Math.max(0, Mth.sin(age * .7F)) * .12F; else arm.yRot += in * Mth.sin(age * .22F) * .06F; }
            case FAR_SKYFALL, FAR_WRECK_LIFT -> { if (main) arm.zRot += Mth.sin(time * 2.4F) * .03F; }
            case FAR_WRECK_CRUSH -> { if (age > 3 && age < 10) arm.yRot += in * Mth.sin(time * 2.6F + (main ? 0 : 2)) * .05F; }
            case FAR_STRETCH -> { if (main) arm.xRot += Mth.sin(time * 2.7F) * .02F; }
            case FAR_THROWN -> arm.xRot += Mth.sin(time * .9F + (main ? 0 : 2.6F)) * .5F;
            case FAR_HANDS_UP -> arm.zRot += Mth.sin(time * .8F + (main ? 0 : 1)) * .04F;
            case FAR_HANG -> { if (!main) arm.xRot += Mth.sin(time * .14F) * .1F; }
            case FAR_LIMP -> { if (main) arm.xRot -= Math.max(0, Mth.sin(age * .1F)) * .14F; }
            case FAR_WEIGHTLESS, FAR_CRADLE -> arm.xRot += Mth.sin(time * .15F + (main ? 0 : 1.4F)) * .05F;
            case KINETIC_AWAKEN -> arm.xRot += Mth.sin(time * 3.7F) * (age < AWAKENED ? main ? .05F * Beats.between(age, 0, AWAKENED) : 0 : .025F) * (main ? 1 : -1);
            default -> { }
        }
    }
    /** One, and then the other one, and then the first one again. */
    private static float thrown(float age, boolean main) { return Math.max(0, Mth.sin((age - 1) * Mth.PI / KineticGeometry.JUGGLE_THROWS + (main ? 0 : Mth.PI))) * Beats.settled(age, 1); }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double out = 0, up = 0, turn = 0;
        switch (pose) {
            case FAR_BOTH, FAR_ROUND_UP -> up = Mth.sin(time * 1.3F + (main ? 0 : 1)) * .008F;
            case FAR_LEAN -> up = Beats.wave(age, 18, .02) * (main ? 1 : -1);
            case FAR_PIN, FAR_CATCH, FAR_CATCH_RUN, FAR_STOP -> { if (main) up = Mth.sin(time * .17F) * .008F; }
            case FAR_JUGGLE -> { float k = keeps(age) * (main ? 1 : -1); up = .09 * k; out = -.05 * k; turn = 8 * k; }
            case FAR_ALL_OF_IT -> { float k = thrown(age, main); up = .12 * k; turn = 14 * k; }
            case FAR_ROW -> { if (main && age > 13 && age < 28) up = -Math.abs(Mth.sin((age - 14) * .8F)) * .04F; }
            case FAR_RABBIT -> { if (main) turn = Math.max(0, Mth.sin(age * .7F)) * 7; else out = Mth.sin(age * .22F) * .015F; }
            case FAR_SKYFALL, FAR_WRECK_LIFT, FAR_STRETCH -> { if (main) out = Mth.sin(time * 2.4F) * .006F; }
            case FAR_WRECK_CRUSH -> { if (age > 3 && age < 10) out = Mth.sin(time * 2.6F + (main ? 0 : 2)) * .012F; }
            case FAR_THROWN -> up = Mth.sin(time * .9F + (main ? 0 : 2.6F)) * .12F;
            case FAR_LIMP -> { if (main) up = Math.max(0, Mth.sin(age * .1F)) * .05F; }
            case FAR_WEIGHTLESS, FAR_CRADLE -> up = Mth.sin(time * .15F + (main ? 0 : 1.4F)) * .015F;
            case KINETIC_AWAKEN -> { if (main && age < AWAKENED) out = up = Mth.sin(time * 3.7F) * .01F * Beats.between(age, 0, AWAKENED); }
            default -> { }
        }
        (main ? h.main() : h.off()).by(out, up, 0).turned(turn, 0).apply(stack, side);
    }
}
