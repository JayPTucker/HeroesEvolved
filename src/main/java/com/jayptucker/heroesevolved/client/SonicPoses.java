package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.sonic.SonicMotion;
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
 * Sonic Resonance's own gestures, in third person ({@link #third}, from {@code PowerArmPoses}) and first person ({@link #first}, from
 * {@code FirstPersonArmGeometry}), as scores ({@link ArmScores}). It comes out of the chest, so the hands only open at their sides: they
 * never point, and in first person they leave the middle of the view to the voice. The timing is {@link SonicMotion}'s.
 */
public final class SonicPoses {
    private SonicPoses() {}

    private static final Map<ArmPose, Score> SCORES = new EnumMap<>(ArmPose.class);
    /** Loose at their sides, palms a little open. */
    private static final Arms EASY = both(-.06, 0, .16);
    private static final FirstHand LOW = FirstHand.LOW, GONE = FirstHand.GONE, AHEAD = FirstHand.AHEAD, OPEN = FirstHand.OPEN, CHEST = FirstHand.CHEST, RAISED = FirstHand.RAISED, WIDE = FirstHand.WIDE, HIP = FirstHand.HIP;
    /** Flat to the ground; by an ear; round the mouth. */
    private static final FirstHand DOWN = AHEAD.by(0, -.2, .06).turned(26, 0), EAR = RAISED.by(.1, .02, .08).turned(-14, 14), MOUTH = RAISED.by(-.12, -.1, .02).turned(0, 10);
    private static final float OUT = SonicMotion.VOICE, PUSHED = SonicMotion.PUSHED, STEADY = SonicMotion.STEADY, THERE = SonicMotion.THERE, FOOT = SonicMotion.DOWN;

    private static Score score(ArmPose pose, double look) { Score s = new Score(look); SCORES.put(pose, s); return s; }

    static {
        // ---- The note
        score(SONIC_CRY, 0).arms(0, both(-.35, .1, .35), null).arms(OUT, arms(.55, 0, .6, .7, 0, .72), Ease.SNAP).arms(PUSHED, arms(-.5, -.1, .75, -.35, -.1, .85), Ease.SMOOTH).arms(STEADY, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.12, -.06, 0), OPEN.by(.12, -.08, 0), null).hands(OUT, WIDE.by(-.02, .02, 0), WIDE.by(0, .02, 0), Ease.SNAP).hands(PUSHED, OPEN.by(.2, -.03, 0), OPEN.by(.22, -.05, 0), Ease.SMOOTH).hands(STEADY, LOW, LOW, Ease.SMOOTH);
        score(SONIC_BRACED, 0).arms(0, both(-.7, .5, .1), null).arms(OUT, both(.42, 0, .85), Ease.SNAP).arms(5, both(.36, 0, .8), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(OUT, WIDE.by(-.04, .06, 0), WIDE.by(-.04, .06, 0), Ease.SNAP).hands(5, WIDE.by(-.04, .04, 0), WIDE.by(-.04, .04, 0), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SONIC_AHEAD, 0).arms(0, both(-.5, .2, .2), null).arms(OUT, arms(.5, 0, .55, .3, 0, .9), Ease.SNAP).arms(5, both(.2, 0, .5), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(OUT, WIDE, WIDE.by(-.03, .04, 0), Ease.SNAP).hands(12, LOW, LOW, Ease.SMOOTH);
        // One fist in their shirt, or it would be if they'd let it.
        score(SONIC_FACE, .3).arms(0, arms(-.9, .2, .2, -.3, 0, .4), null).arms(OUT, arms(-1.2, .3, .05, .75, 0, .5), Ease.DRIVE).arms(5, arms(-1.15, .3, .05, .7, 0, .5), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(OUT, AHEAD.by(.03, -.08, -.02), GONE, Ease.DRIVE).hands(5, AHEAD.by(.03, -.09, 0), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SONIC_SHOUT, 0).arms(0, both(-.9, .55, .05), null).arms(OUT, arms(.65, 0, .55, .5, 0, .75), Ease.SNAP).arms(5, both(.45, 0, .6), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(OUT, WIDE.by(-.05, .03, 0), WIDE.by(-.03, .05, 0), Ease.SNAP).hands(5, WIDE, WIDE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Both hands made into one small hole for it to go through.
        score(SONIC_CUP, .6).arms(0, both(-1.2, .5, 0), null).arms(OUT, arms(-1.95, .52, -.1, -1.85, .55, -.08), Ease.SNAP).arms(5, arms(-1.92, .5, -.08, -1.82, .53, -.06), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(OUT, MOUTH, MOUTH.by(.01, -.03, 0), Ease.SNAP).hands(5, MOUTH.by(.01, -.01, 0), MOUTH.by(.02, -.04, 0), Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(SONIC_HOWL, 0).arms(0, both(-.5, .3, .2), null).arms(2, arms(-.2, 0, 1.25, -.35, 0, 1.1), Ease.SNAP).arms(8, both(-.2, 0, 1.15), Ease.SMOOTH).arms(15, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(2, OPEN.by(.26, .02, 0), OPEN.by(.24, -.04, .02), Ease.SNAP).hands(8, OPEN.by(.26, -.02, 0), OPEN.by(.24, -.04, .02), Ease.SMOOTH).hands(15, LOW, LOW, Ease.SMOOTH);
        score(SONIC_ENCORE, 0).arms(0, both(-.8, .5, 0), null).arms(5, both(-.6, .75, 0), Ease.SMOOTH).arms(7, arms(-1.0, -.3, 1.75, -.9, -.3, 1.6), Ease.SNAP).arms(12, both(-.95, -.3, 1.6), Ease.SMOOTH).arms(22, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(5, CHEST.by(-.06, -.04, .02), CHEST.by(-.06, -.05, .02), Ease.SMOOTH).hands(7, RAISED.by(.14, .06, 0), RAISED.by(.14, .04, 0), Ease.SNAP).hands(12, RAISED.by(.14, .03, 0), RAISED.by(.14, .02, 0), Ease.SMOOTH).hands(22, LOW, LOW, Ease.SMOOTH);
        score(SONIC_RELEASE, 0).arms(0, both(-1.2, .85, 0), null).arms(1.5, arms(.3, 0, 1.25, .2, 0, 1.4), Ease.SNAP).arms(5, both(.15, 0, 1.2), Ease.SMOOTH).arms(12, both(-.25, .05, .12), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(1.5, WIDE.by(-.06, .16, 0), WIDE.by(-.06, .14, 0), Ease.SNAP).hands(5, WIDE.by(-.04, .1, 0), WIDE.by(-.04, .08, 0), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SONIC_SING, 0).arms(0, both(-.4, .3, .1), null).arms(5, both(-.62, -.35, .62), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, OPEN.by(.14, -.02, 0).turned(-12, 10), OPEN.by(.14, -.04, 0).turned(-12, 10), Ease.SMOOTH);

        // ---- The breath, and the push
        score(SONIC_GATHER, 0).arms(0, both(-.3, -.1, .7), null).arms(6, both(-.55, -.2, .95), Ease.SMOOTH).arms(20, both(-.95, .45, .25), Ease.SMOOTH).arms(SonicMotion.BUILT, both(-1.3, 1.0, 0), Ease.SMOOTH)
                .hands(0, WIDE, WIDE, null).hands(6, OPEN.by(.24, .04, 0), OPEN.by(.24, .02, 0), Ease.SMOOTH).hands(20, OPEN.by(.02, -.04, .02), OPEN.by(.02, -.06, .02), Ease.SMOOTH).hands(SonicMotion.BUILT, CHEST.by(-.04, .03, 0), CHEST.by(-.04, .01, 0), Ease.SMOOTH);
        score(SONIC_SCREAM, 0).arms(0, both(-.2, .1, .3), null).arms(4, arms(.62, 0, .6, .5, 0, .8), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(4, WIDE.by(-.02, .02, 0), WIDE, Ease.SMOOTH);
        score(SONIC_VAULT, 0).arms(0, both(-.5, .1, .15), null).arms(2, arms(-.15, 0, 1.0, -.1, 0, 1.15), Ease.SNAP).arms(8, both(-.6, -.1, 1.0), Ease.SMOOTH).arms(16, both(-.3, 0, .5), Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(2, WIDE.by(-.05, .06, 0), WIDE.by(-.05, .04, 0), Ease.SNAP).hands(8, OPEN.by(.24, -.02, 0), OPEN.by(.24, -.04, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(SONIC_DIVE, 0).arms(0, both(-.3, 0, .6), null).arms(4, arms(.4, 0, .5, .5, 0, .6), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(4, GONE, GONE, Ease.SMOOTH);
        score(SONIC_LANDED, 0).arms(0, both(-.6, 0, .6), null).arms(2, arms(.2, 0, .85, -.55, .1, .1), Ease.SNAP).arms(5, arms(.18, 0, .8, -.52, .1, .1), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(2, GONE, DOWN, Ease.SNAP).hands(5, GONE, DOWN.by(0, .02, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        // Palms up and flat to it.
        score(SONIC_WALL, .5).arms(0, both(-1.0, .5, 0), null).arms(THERE, arms(-1.62, -.12, .16, -1.5, -.12, .2), Ease.SNAP).arms(8, both(-1.45, -.1, .16), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(THERE, AHEAD.by(.05, .04, -.08).turned(-16, 0), AHEAD.by(.07, .02, -.06).turned(-16, 0), Ease.SNAP).hands(8, AHEAD.by(.06, 0, -.04).turned(-16, 0), AHEAD.by(.08, -.02, -.02).turned(-16, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(SONIC_SHOVE, .7).arms(0, arms(-.9, .25, .1, -1.0, .3, .1), null).arms(FOOT, arms(-1.55, .06, .04, -1.42, .1, .06), Ease.DRIVE).arms(5, arms(-1.5, .06, .05, -1.38, .1, .06), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(.04, 0, .06), CHEST.by(.04, 0, .04), null).hands(FOOT, AHEAD.by(0, .03, -.14).turned(-10, 0), AHEAD.by(.02, 0, -.12).turned(-10, 0), Ease.DRIVE).hands(5, AHEAD.by(0, .02, -.12).turned(-10, 0), AHEAD.by(.02, 0, -.1).turned(-10, 0), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SONIC_PRESS, 0).arms(0, both(-1.4, .1, .3), null).arms(2, both(-.5, -.05, .35), Ease.SNAP).arms(8, both(-.45, -.05, .4), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, OPEN, null).hands(2, DOWN.by(.05, -.04, 0), DOWN.by(.06, -.05, 0), Ease.SNAP).hands(8, DOWN.by(.06, 0, 0), DOWN.by(.07, -.01, 0), Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SONIC_RIDE, 0).arms(0, both(-.6, 0, .6), null).arms(3, arms(-.7, -.35, 1.2, -.35, 0, 1.25), Ease.SNAP).hands(0, OPEN, LOW, null).hands(3, OPEN.by(.22, .02, 0), OPEN.by(.26, -.06, 0), Ease.SNAP);
        score(SONIC_STAMP, 0).arms(0, both(-.7, -.1, .9), null).arms(FOOT, arms(.4, 0, .5, -.75, .3, .2), Ease.DRIVE).arms(5, arms(.35, 0, .5, -.7, .3, .2), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.2, .04, 0), OPEN.by(.2, .02, 0), null).hands(FOOT, LOW.by(.06, 0, 0), CHEST.by(.02, -.08, 0), Ease.DRIVE).hands(14, LOW, LOW, Ease.SMOOTH);

        // ---- A hand
        // Between finger and thumb, and up; the other one's at their throat, to feel it.
        score(SONIC_PLUCK, .5).arms(0, arms(-1.1, .35, 0, -.6, .5, .1), null).arms(THERE, arms(-1.72, .12, .12, -1.35, 1.0, .1), Ease.SNAP).arms(6, arms(-1.6, .14, .14, -1.3, 1.0, .1), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(THERE, AHEAD.by(-.02, .12, -.06).turned(-10, 0), LOW, Ease.SNAP).hands(6, AHEAD.by(0, .08, -.02).turned(-6, 0), LOW, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // Round, like a dial.
        score(SONIC_TURN, .5).arms(0, arms(-1.35, -.15, .35, -.2, 0, .2), null).arms(THERE + .5, arms(-1.4, .45, .02, -.2, 0, .25), Ease.SNAP).arms(7, arms(-1.3, .6, 0, -.2, 0, .25), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.04, .04, 0), GONE, null).hands(THERE + .5, AHEAD.by(-.12, .06, -.04).turned(-6, -16), GONE, Ease.SNAP).hands(7, AHEAD.by(-.16, .02, 0).turned(-4, -24), GONE, Ease.SMOOTH).hands(14, LOW, GONE, Ease.SMOOTH);
        score(SONIC_TURN_UP, 0).arms(0, both(-.5, .1, .15), null).arms(4, arms(-2.25, -.1, .35, -2.05, -.1, .4), Ease.SNAP).arms(8, both(-2.1, -.1, .35), Ease.SMOOTH).arms(16, EASY, Ease.SMOOTH)
                .hands(0, DOWN, DOWN, null).hands(4, RAISED.by(-.02, .06, 0), RAISED.by(0, .04, 0), Ease.SNAP).hands(8, RAISED.by(-.02, .03, 0), RAISED.by(0, .01, 0), Ease.SMOOTH).hands(16, LOW, LOW, Ease.SMOOTH);
        score(SONIC_HANG, 0).arms(0, arms(-1.4, .1, .1, -.3, 0, .4), null).arms(THERE + .5, arms(-3.0, -.05, .12, .25, 0, .6), Ease.SNAP).arms(8, arms(-2.8, -.05, .16, .2, 0, .55), Ease.SMOOTH).arms(14, EASY, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(THERE + .5, RAISED.by(-.06, .16, -.02), GONE, Ease.SNAP).hands(8, RAISED.by(-.04, .1, 0), GONE, Ease.SMOOTH).hands(14, LOW, LOW, Ease.SMOOTH);
        score(SONIC_SHOULDER, 0).arms(0, arms(-1.3, 0, .2, -.2, 0, .2), null).arms(2, arms(-2.2, .2, .55, -.15, 0, .3), Ease.SNAP).arms(6, arms(-2.1, .2, .6, -.1, 0, .3), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, OPEN, LOW, null).hands(2, EAR.by(.04, .02, 0), LOW, Ease.SNAP).hands(6, EAR.by(.06, 0, .02), LOW, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        // Three fingers of each, held out to somebody.
        score(SONIC_CHORD, .5).arms(0, both(-.7, .5, 0), null).arms(4, arms(-1.25, -.1, .22, -1.05, -.1, .3), Ease.SMOOTH).arms(10, arms(-1.2, -.12, .26, -1.0, -.12, .32), Ease.SMOOTH).arms(18, EASY, Ease.SMOOTH)
                .hands(0, CHEST, CHEST, null).hands(4, OPEN.by(-.02, .04, -.04).turned(-14, 0), OPEN.by(0, 0, -.02).turned(-14, 0), Ease.SMOOTH).hands(10, OPEN.by(0, .02, -.02).turned(-14, 0), OPEN.by(.02, -.02, 0).turned(-14, 0), Ease.SMOOTH).hands(18, LOW, LOW, Ease.SMOOTH);
        // A forearm for it to ring on.
        score(SONIC_ANSWER, .4).arms(0, arms(-1.2, .9, .1, -.5, 0, .3), null).arms(2, arms(-1.5, -.2, .25, .4, 0, .5), Ease.SNAP).arms(4, arms(-1.45, -.24, .28, .35, 0, .5), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, CHEST.by(-.16, .08, -.04), LOW, null).hands(2, OPEN.by(.02, .06, -.08), GONE, Ease.SNAP).hands(4, OPEN.by(.04, .04, -.06), GONE, Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SONIC_CONDUCT, 0).arms(0, both(-.8, .2, .1), null).arms(SonicMotion.RAISED, both(-2.3, -.1, .3), Ease.SMOOTH).arms(SonicMotion.LAST_BEAT, both(-2.2, -.1, .3), Ease.SMOOTH).arms(SonicMotion.LAST_BEAT + 6, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(SonicMotion.RAISED, RAISED.by(.02, .06, 0), RAISED.by(.02, .04, 0), Ease.SMOOTH).hands(SonicMotion.LAST_BEAT, RAISED.by(.02, .06, 0), RAISED.by(.02, .04, 0), Ease.SMOOTH).hands(SonicMotion.LAST_BEAT + 6, LOW, LOW, Ease.SMOOTH);

        // ---- The hush
        score(SONIC_LISTEN, 0).arms(0, arms(-.9, .2, .2, -.1, 0, .18), null).arms(3, arms(-2.35, .12, .62, -.05, 0, .3), Ease.SMOOTH).arms(12, arms(-2.32, .12, .6, -.05, 0, .28), Ease.SMOOTH).arms(24, EASY, Ease.SMOOTH)
                .hands(0, LOW, GONE, null).hands(3, EAR, GONE, Ease.SMOOTH).hands(12, EAR.by(0, -.01, 0), GONE, Ease.SMOOTH).hands(24, LOW, GONE, Ease.SMOOTH);
        SCORES.put(SONIC_LISTENING, new Score(0).arms(0, EASY, null).arms(6, arms(-2.25, .12, .6, -.35, .75, .02), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(6, EAR, LOW, Ease.SMOOTH));
        // A hand flat on their own chest.
        score(SONIC_HUM, 0).arms(0, both(-.3, .2, .1), null).arms(5, arms(-1.05, 1.0, .02, -.75, .95, .04), Ease.SMOOTH).hands(0, LOW, LOW, null).hands(5, CHEST.by(-.08, .01, 0), CHEST.by(-.06, -.08, .02), Ease.SMOOTH);
        score(SONIC_HUSH, 0).arms(0, arms(-1.1, .4, .1, -.1, 0, .15), null).arms(3, arms(-2.12, .72, -.02, -.55, -.1, .5), Ease.SMOOTH).arms(16, arms(-2.1, .72, -.02, -.5, -.1, .5), Ease.SMOOTH).arms(26, EASY, Ease.SMOOTH)
                .hands(0, CHEST, LOW, null).hands(3, MOUTH.by(-.02, .02, 0), DOWN.by(.12, .02, 0), Ease.SMOOTH).hands(16, MOUTH.by(-.02, .02, 0), DOWN.by(.12, .01, 0), Ease.SMOOTH).hands(26, LOW, LOW, Ease.SMOOTH);
        // Palms down, a bit out from the sides: don't tread on anything.
        score(SONIC_SOFT, 0).arms(0, both(-.3, 0, .2), null).arms(3, arms(-.45, -.1, .72, -.25, 0, .8), Ease.SMOOTH).arms(12, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(3, OPEN.by(.22, -.08, .02), OPEN.by(.22, -.1, .02), Ease.SMOOTH).hands(12, LOW, LOW, Ease.SMOOTH);
        score(SONIC_OFFBEAT, 0).arms(0, arms(-.6, 0, .6, -.4, 0, .5), null).arms(2, arms(-.25, 0, .95, -.95, .5, .2), Ease.SNAP).arms(10, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.2, 0, 0), LOW, null).hands(2, WIDE, CHEST.by(.02, -.04, 0), Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        score(SONIC_HOARSE, 0).arms(0, arms(-.9, .4, .1, -.1, 0, .2), null).arms(5, arms(-1.62, .98, .1, -.35, .55, .05), Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(5, CHEST.by(-.06, .1, .02), LOW, Ease.SMOOTH);

        // ---- Call and Answer
        // From out wide, both hands, together by their ear.
        score(SONIC_CLAP, .6).arms(0, both(-1.45, -.85, .2), null).arms(THERE, arms(-1.72, .28, 0, -1.68, .28, 0), Ease.SNAP).arms(4, both(-1.55, .1, .05), Ease.SMOOTH).arms(10, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.3, .14, 0), OPEN.by(.3, .14, 0), null).hands(THERE, AHEAD.by(-.17, .12, -.08), AHEAD.by(-.17, .1, -.06), Ease.SNAP).hands(4, AHEAD.by(-.08, .06, -.04), AHEAD.by(-.08, .04, -.02), Ease.SMOOTH).hands(10, LOW, LOW, Ease.SMOOTH);
        score(SONIC_STOMP, 0).arms(0, arms(-1.0, -.2, .7, -.5, 0, .8), null).arms(FOOT, arms(.5, 0, .45, -.9, .45, .1), Ease.DRIVE).arms(5, arms(.42, 0, .45, -.85, .45, .1), Ease.SMOOTH).arms(11, EASY, Ease.SMOOTH)
                .hands(0, OPEN.by(.18, .06, 0), OPEN.by(.22, 0, 0), null).hands(FOOT, LOW.by(.08, 0, 0), CHEST.by(.02, -.02, 0), Ease.DRIVE).hands(11, LOW, LOW, Ease.SMOOTH);
        score(SONIC_SLAP, 0).arms(0, arms(-2.4, -.1, .4, -.2, 0, .4), null).arms(THERE + .5, arms(-.62, .15, .05, .15, 0, .95), Ease.DRIVE).arms(5, arms(-.6, .15, .05, .1, 0, .85), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, RAISED.by(.02, .06, 0), LOW, null).hands(THERE + .5, DOWN.by(-.04, -.03, -.02), GONE, Ease.DRIVE).hands(5, DOWN.by(-.04, -.01, 0), GONE, Ease.SMOOTH).hands(13, LOW, LOW, Ease.SMOOTH);
        score(SONIC_BACK, 0).arms(0, both(-.4, .1, .2), null).arms(2, arms(-1.15, -.1, .8, -1.0, -.1, .9), Ease.SNAP).arms(7, both(-.6, 0, .7), Ease.SMOOTH).arms(13, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(2, OPEN.by(.2, .04, 0), OPEN.by(.2, .02, 0), Ease.SNAP).hands(13, LOW, LOW, Ease.SMOOTH);
        score(SONIC_LATE, 0).arms(0, EASY, null).arms(2, arms(-.5, .1, .3, -.15, 0, 1.0), Ease.SNAP).arms(10, EASY, Ease.SMOOTH).hands(0, LOW, LOW, null).hands(2, LOW, WIDE, Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);
        score(SONIC_LATE_RIGHT, 0).arms(0, EASY, null).arms(2, arms(-.15, 0, 1.0, -.5, .1, .3), Ease.SNAP).arms(10, EASY, Ease.SMOOTH).hands(0, LOW, LOW, null).hands(2, WIDE, LOW, Ease.SNAP).hands(10, LOW, LOW, Ease.SMOOTH);

        // Hands over their ears; and then away, and everything goes with them.
        score(SONIC_AWAKEN, 0).arms(0, both(-1.2, .1, .3), null).arms(6, both(-2.45, .12, .6), Ease.SMOOTH).arms(SonicMotion.AWAKENED, both(-2.5, .16, .62), Ease.SMOOTH).arms(SonicMotion.AWAKENED + 1.5, arms(.3, 0, 1.2, .2, 0, 1.35), Ease.SNAP)
                .arms(SonicMotion.AWAKENED + 11, both(.05, 0, .9), Ease.SMOOTH).arms(SonicMotion.AWAKENED + 25, EASY, Ease.SMOOTH)
                .hands(0, LOW, LOW, null).hands(6, EAR, EAR, Ease.SMOOTH).hands(SonicMotion.AWAKENED, EAR.by(-.03, .02, 0), EAR.by(-.03, .02, 0), Ease.SMOOTH).hands(SonicMotion.AWAKENED + 1.5, WIDE.by(-.06, .14, 0), WIDE.by(-.06, .12, 0), Ease.SNAP)
                .hands(SonicMotion.AWAKENED + 11, WIDE, WIDE, Ease.SMOOTH).hands(SonicMotion.AWAKENED + 25, LOW, LOW, Ease.SMOOTH);
    }

    public static boolean owns(ArmPose pose) { return SCORES.containsKey(pose); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float ageInTicks, float aimX, float aimY, ModelPart main, ModelPart off, float inward) {
        float age = ClientArmPoseState.ageTicks(id);
        Score s = SCORES.get(pose);
        pose(s, s.arms(age), aimX, aimY, main, off, inward, work(pose, age, ageInTicks));
        if (pose == SONIC_CONDUCT) { main.xRot += 1.3F * SonicMotion.downbeat(age); off.xRot += 1.2F * SonicMotion.downbeat(age - .5F); }
        legs(model, pose, age, ageInTicks, main == model.rightArm);
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        Hands h = SCORES.get(pose).hands(age);
        double push = pose == SONIC_CONDUCT ? -.16 * SonicMotion.downbeat(main ? age : age - .5F) : work(pose, age, time) * (main ? .3 : -.3);
        (main ? h.main() : h.off()).by(0, push, 0).apply(stack, side);
    }

    /** It goes through the hands as well. */
    private static float work(ArmPose pose, float age, float time) {
        return switch (pose) {
            case SONIC_SCREAM -> .05F * Mth.sin(time * 3.9F);
            case SONIC_CRY, SONIC_SHOUT, SONIC_BRACED, SONIC_FACE -> .05F * Mth.sin(time * 3.7F) * Beats.between(age, 1, 2) * (1 - Beats.between(age, 4, 8));
            case SONIC_GATHER -> .045F * Mth.sin(time * 3.3F) * Beats.between(age, 14, SonicMotion.BUILT);
            case SONIC_RELEASE, SONIC_ENCORE -> .05F * Mth.sin(time * 3.5F) * (1 - Beats.between(age, 8, 14));
            case SONIC_AWAKEN -> age < SonicMotion.AWAKENED ? .06F * Beats.between(age, 0, SonicMotion.AWAKENED) * Mth.sin(time * 3.7F) : 0;
            case SONIC_SING -> .06F * (float) Beats.wave(age, SonicMotion.SWAY, 1);
            case SONIC_RIDE -> .12F * Mth.sin(time * .6F);
            case SONIC_WALL -> .03F * Mth.sin(time * 3.1F);
            default -> .012F * Mth.sin(time * .2F);
        };
    }

    private static void legs(PlayerModel<?> model, ArmPose pose, float age, float time, boolean rightHanded) {
        ModelPart main = rightHanded ? model.rightLeg : model.leftLeg, off = rightHanded ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // Knees up over it, and then trailing.
            case SONIC_VAULT, SONIC_BACK -> { float up = Beats.move(age, 0, 2, Ease.SNAP), on = Beats.move(age, 6, 13, Ease.SMOOTH); main.xRot = Mth.lerp(on, -.95F * up, .1F); off.xRot = Mth.lerp(on, -.55F * up, -.1F); }
            case SONIC_DIVE -> { main.xRot = .3F + .1F * Mth.sin(time * .9F); off.xRot = .12F - .1F * Mth.sin(time * .9F); }
            case SONIC_STAMP -> main.xRot = age < SonicMotion.DOWN ? -.9F * (1 - Beats.move(age, .6F, SonicMotion.DOWN, Ease.DRIVE)) : main.xRot;
            case SONIC_STOMP -> off.xRot = age < SonicMotion.DOWN ? -1.1F * (1 - Beats.move(age, .6F, SonicMotion.DOWN, Ease.DRIVE)) : off.xRot;
            default -> { return; }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
}
