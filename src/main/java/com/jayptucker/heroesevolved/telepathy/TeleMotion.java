package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import java.util.EnumMap;
import java.util.Map;

/**
 * How a telepath moves: somebody listening to you, and to the person behind you, at the same time. What leads is the <b>head</b>, which
 * goes over to one side ({@link BodyPose#cock}), and then two fingers. They never hurry, they never push, and there isn't a fist in it.
 *
 * <p>Four families. <b>The tilt</b> (looking, and not being where the blow lands): the head goes, and nothing below the neck does.
 * <b>The pluck</b> (taking): finger and thumb, a small quick pull, like a hair off somebody's coat. <b>The give</b>: the hand opens and the
 * wrist flicks, and they're already looking at somebody else, so the head goes round with the shoulders. <b>The strings</b> (puppets):
 * both hands out low, fingers down, and the shoulders do what the puppet's do. Besides those there's what's done for friends, and Two
 * Fingers, which is every blow small and in exactly the right place. The arms are {@code client/TelepathyPoses}', on the same ticks.
 */
public final class TeleMotion {
    /** Fingers reach the temple (or both) by here; for the ones that look a long time, the head's settled by {@link #FIXED}. */
    public static final float LIFTED = 4, FIXED = 10;
    /** The head's gone over by here. It's the quickest thing they do. */
    public static final float OVER = 1.6F;
    /** Taken: finger and thumb closed on it until here, and out by here. */
    public static final float PINCHED = 1.2F, OUT = 3.2F;
    /** Given: the hand open by here, and they've looked away by here. */
    public static final float GIVEN = 2, ELSEWHERE = 5;
    /** Command: two fingers raised by here, then a sharp point between these. */
    public static final float POINTING = 2, POINTED = 3.5F;
    /** Persuade: the palm out by here. */
    public static final float REACHED = 5;
    /** Hive: raised by here, then opened out between these. */
    public static final float RAISED = 5, OPENING = 8, OPENED = 14;
    /** Memory: the palm passes before the eyes until here. */
    public static final float SWEPT = 18;
    /** The awakening: every voice at once until here (its charge, in ticks), then the head thrown back and the arms open. */
    public static final int AWAKENED = 60;
    /** A telepath breathes slowly: one breath every this many ticks. */
    public static final float BREATH = 40;
    /** The puppet's step, in ticks, which their shoulders do too. */
    public static final float STEP = 9;

    private static final Map<ArmPose, Beats> BODIES = new EnumMap<>(ArmPose.class);

    /** Easy, with the weight on one leg and the other foot out of the way. */
    private static BodyPose easy(double fold, double turn) { return BodyPose.torso(fold, turn, 0).hips(.6, 0).stand(.5, 1, 2, -2.2); }
    private static final BodyPose REST = easy(0, 4).cock(5);
    /** The old way of standing, for the ones that press on a mind. */
    private static BodyPose square(double fold, double turn, double tilt) { return BodyPose.torso(fold, turn, tilt).stand(1.5, -3.5, 1.5, 3); }

    private static void put(ArmPose pose, Beats beats) { BODIES.put(pose, beats); }

    static {
        // ---- The tilt: nothing below the neck
        put(ArmPose.MIND_LOOK, Beats.from(REST).to(OVER, easy(0, 4).head(-4, 0).cock(23), Ease.SNAP).hold(7).to(13, easy(0, 4).cock(9), Ease.SMOOTH));
        put(ArmPose.MIND_DEEP, Beats.from(easy(0, 4).cock(12)).to(5, easy(4, 4).head(8, 0).cock(24), Ease.SMOOTH).to(40, easy(7, 6).head(13, 0).cock(29), Ease.SMOOTH));
        put(ArmPose.MIND_LOOK_DOWN, Beats.from(BodyPose.torso(6, 0, 0).head(12, 0)).to(3, BodyPose.torso(15, 4, 0).head(30, 0).cock(17), Ease.SNAP).hold(9)
                .to(15, BodyPose.torso(2, 0, 0).head(4, 0).cock(5), Ease.SMOOTH));
        // An ear to whoever's going by.
        put(ArmPose.MIND_BRUSH, Beats.from(BodyPose.torso(7, -8, -2).head(-4, .3).cock(10)).to(2, BodyPose.torso(8, -18, 3).head(-4, .7).cock(24), Ease.SNAP).hold(8)
                .to(14, BodyPose.torso(5, 0, 0).cock(5), Ease.SMOOTH));
        put(ArmPose.MIND_EYE, Beats.from(REST).to(3, easy(3, 12).head(5, 0).cock(-15), Ease.SMOOTH).hold(16).to(21, REST, Ease.SMOOTH));
        put(ArmPose.MIND_KNEW, Beats.from(BodyPose.torso(-5, -10, -6).stand(2.4, -2, 2.4, 2).head(3, 0).cock(-16)).to(2.5F, easy(1, 14).head(-5, 0).cock(18), Ease.SNAP).hold(8)
                .to(13, REST, Ease.SMOOTH));
        // A few inches, with their hands behind their back, and their eyes still level. Written for the main side; LEFT and RIGHT are the world's.
        put(ArmPose.MIND_LEAN_RIGHT, Beats.from(BodyPose.torso(2, 0, 9).hips(.6, 0).stand(2.6, -.6, 2.6, .8).cock(-8)).to(OVER, BodyPose.torso(3, 4, 27).hips(1.5, 0).stand(3.4, -.6, 2.4, .8).head(0, 0).cock(-24), Ease.SNAP)
                .hold(6.5F).to(12, easy(0, 0).cock(-4), Ease.SMOOTH));
        put(ArmPose.MIND_LEAN_BACK, Beats.from(BodyPose.torso(-10, 0, 0).hips(0, -.3).stand(1.8, -2.6, 1.8, 3)).to(OVER, BodyPose.torso(-31, 4, 0).hips(0, .8).stand(2, -4, 2, 4.4).head(22, 0).cock(10), Ease.SNAP)
                .hold(6.5F).to(12, easy(0, 0).cock(4), Ease.SMOOTH));
        // No idea. None.
        put(ArmPose.MIND_WHAT, Beats.from(easy(4, 0).head(6, 0)).to(2, easy(-7, 0).lift(.3).head(-4, 0).cock(-25), Ease.SNAP).hold(8).to(12, REST, Ease.SMOOTH));

        // ---- The pluck: there, and out, and an ear to it as it goes by
        put(ArmPose.MIND_PLUCK, Beats.from(BodyPose.torso(5, 24, 3).hips(0, 1).stand(1, -5, 1.2, 4).aim(1, 0)).hold(PINCHED)
                .to(OUT, BodyPose.torso(-3, -4, -1).hips(0, -.5).stand(1, -4.4, 1.2, 3.6).head(-2, 0).cock(17), Ease.SNAP).hold(6.5F).to(12, REST, Ease.SMOOTH));
        // One, and the one under it.
        put(ArmPose.MIND_PLUCK_TWO, Beats.from(BodyPose.torso(8, 26, 3).hips(0, 1.2).stand(1, -5.4, 1.2, 4.4).aim(1, 0)).hold(PINCHED)
                .to(4.5F, BodyPose.torso(10, -24, -3).hips(0, 1.4).stand(1, -5.4, 1.2, 4.4).aim(0, 1), Ease.DRIVE).hold(6)
                .to(8.5F, BodyPose.torso(-7, 0, 0).hips(0, -.8).stand(1.6, -4, 1.6, 3.6).head(-6, 0).cock(12), Ease.SNAP).hold(11).to(15, REST, Ease.SMOOTH));
        // Everybody down there, and one of them comes up in the hand.
        put(ArmPose.MIND_SCOOP, Beats.from(BodyPose.torso(20, -22, -5).head(10, .1)).to(4, BodyPose.torso(34, 24, 5).head(4, .1), Ease.DRIVE)
                .to(8, BodyPose.torso(-5, 10, 0).head(-4, 0).cock(16), Ease.SNAP).hold(11).to(15, BodyPose.torso(1, 0, 0).cock(5), Ease.SMOOTH));
        put(ArmPose.MIND_LIFT, Beats.from(BodyPose.torso(8, -20, -5).head(-4, .2)).hold(PINCHED).to(3.5F, BodyPose.torso(6, 14, 2).head(-4, .1).cock(17), Ease.SNAP).hold(7).to(12, BodyPose.torso(4, 0, 0).cock(5), Ease.SMOOTH));
        put(ArmPose.MIND_SOOTHE, Beats.from(BodyPose.torso(3, 10, 0).stand(.9, -4, 1.1, 3.2)).to(3, BodyPose.torso(7, 18, 2).hips(0, .8).stand(.9, -4.8, 1.1, 4).head(4, 0).cock(14).aim(1, 0), Ease.SMOOTH)
                .hold(9).to(13, BodyPose.torso(-3, 2, 0).hips(0, -.4).stand(.9, -3.6, 1.1, 3).head(-2, 0).cock(8), Ease.SMOOTH).to(17, REST, Ease.SMOOTH));
        // It would have landed. It's in their hand.
        put(ArmPose.MIND_CATCH, Beats.from(BodyPose.torso(-6, -26, -9).hips(-.6, -.6).stand(2, -3, 2, 3.6).head(2, 0).cock(-12)).hold(2)
                .to(4.5F, BodyPose.torso(-1, 8, 1).hips(0, 0).stand(1.6, -3, 1.6, 3).head(4, 0).cock(18), Ease.SNAP).hold(8).to(13, REST, Ease.SMOOTH));

        // ---- The give: the head goes round with the shoulders, to somebody else
        put(ArmPose.MIND_GIVE, Beats.from(BodyPose.torso(-1, -10, -1).stand(1, -3, 1.2, 2.6).cock(10)).to(GIVEN, BodyPose.torso(4, 20, 3).hips(0, .8).stand(1, -4.6, 1.2, 3.8).aim(1, 0), Ease.SNAP)
                .to(ELSEWHERE, BodyPose.torso(-1, -22, -1).stand(1, -3.6, 1.2, 3).head(-2, 1).cock(-9).aim(1, 0), Ease.SMOOTH).hold(8.5F).to(12, REST, Ease.SMOOTH));
        // With the thumb. It isn't coming out again.
        put(ArmPose.MIND_PRESS_IN, Beats.from(BodyPose.torso(6, 0, 0).hips(0, .6).stand(1.2, -4.6, 1.2, 3.8).aim(1, 1)).to(4, BodyPose.torso(17, 6, 0).hips(0, 2).stand(1.2, -6.6, 1.2, 5.6).head(-8, 0).aim(1, 1), Ease.DRIVE)
                .to(11, BodyPose.torso(21, 9, 0).hips(0, 2.3).stand(1.2, -7, 1.2, 6).head(-9, 0).cock(9).aim(1, 1), Ease.SMOOTH).to(17, REST, Ease.SMOOTH));
        put(ArmPose.MIND_SPRINKLE, Beats.from(BodyPose.torso(10, 8, 0).head(8, 0)).to(2.5F, BodyPose.torso(26, 14, 3).head(12, 0).cock(12), Ease.SMOOTH).hold(9).to(14, BodyPose.torso(2, 0, 0).cock(4), Ease.SMOOTH));
        // Over the shoulder, without looking where it's gone.
        put(ArmPose.MIND_TOSS, Beats.from(BodyPose.torso(14, -22, -6).head(-4, .3)).hold(1).to(3.5F, BodyPose.torso(6, 26, 4).head(-3, 0), Ease.DRIVE).to(6, BodyPose.torso(3, -18, -2).head(-2, 1).cock(-8), Ease.SMOOTH)
                .to(12, BodyPose.torso(4, 0, 0).cock(4), Ease.SMOOTH));
        put(ArmPose.MIND_BECKON, Beats.from(easy(0, 6)).to(3, easy(-3, 14).head(3, 0).cock(-12).aim(1, 0), Ease.SMOOTH).hold(14).to(19, REST, Ease.SMOOTH));
        // In at one side and out at the other.
        put(ArmPose.MIND_PASS_ON, Beats.from(BodyPose.torso(2, -30, -5).hips(-.5, 0).stand(1.8, -3, 1.8, 3).head(0, .4).cock(-8)).hold(1.2F)
                .to(4.5F, BodyPose.torso(3, 30, 5).hips(.6, .4).stand(1.8, -3.6, 1.8, 3.4).head(-2, .2).cock(8), Ease.DRIVE).hold(7).to(13, REST, Ease.SMOOTH));
        put(ArmPose.MIND_OFFER, Beats.from(easy(1, 8)).to(3, BodyPose.torso(3, 18, 2).hips(0, .3).stand(.9, -4, 1.1, 3.2).head(-2, 0).cock(13).aim(1, 0), Ease.SMOOTH));
        // Back in where it came from, and then it's their idea.
        put(ArmPose.MIND_SELF, Beats.from(easy(2, 0).head(8, 0)).to(4, easy(5, 2).head(15, 0).cock(16), Ease.SMOOTH).hold(7).to(9, easy(-4, 0).lift(.2).head(-9, 0).cock(-6), Ease.SNAP).hold(13).to(17, REST, Ease.SMOOTH));
        put(ArmPose.MIND_NOISE, Beats.from(BodyPose.torso(-6, 0, 0).stand(2, -2.4, 2, 2.6).head(-6, 0)).to(4, BodyPose.torso(27, -6, -4).hips(0, -.4).stand(3.4, -2.8, 3.4, 3.2).head(20, .3).cock(10), Ease.SNAP));

        // ---- Together
        put(ArmPose.MIND_LINK, Beats.from(easy(1, 6)).to(2.5F, BodyPose.torso(4, 16, 2).hips(0, .5).stand(.9, -4, 1.1, 3.2).head(0, 0).cock(11).aim(1, 0), Ease.SMOOTH).hold(9).to(14, REST, Ease.SMOOTH));
        // Arms out to all of them, and then all of them in.
        put(ArmPose.MIND_GATHER, Beats.from(square(4, 0, 0).head(6, 0)).to(5, BodyPose.torso(-13, 0, 0).hips(0, .3).stand(2.4, -2.8, 2.4, 2.8).head(-8, 0), Ease.SMOOTH).hold(7)
                .to(11, BodyPose.torso(13, 0, 0).hips(0, -.4).stand(2.6, -2.8, 2.6, 2.8).head(9, 0).cock(9), Ease.DRIVE).hold(14.5F).to(19, REST, Ease.SMOOTH));
        put(ArmPose.MIND_BIRD, Beats.from(BodyPose.torso(2, 6, 0)).to(4, BodyPose.torso(-12, 12, 5).head(-22, 0).cock(-13), Ease.SMOOTH).hold(14).to(19, BodyPose.torso(0, 0, 0).cock(4), Ease.SMOOTH));
        put(ArmPose.MIND_THIS_WAY, Beats.from(BodyPose.torso(4, -30, -6).head(-3, .7)).hold(1).to(4, BodyPose.torso(11, 24, 4).head(-5, 0), Ease.DRIVE).hold(7).to(13, BodyPose.torso(6, 0, 0), Ease.SMOOTH));
        put(ArmPose.MIND_HUSH, Beats.from(REST).to(2.5F, easy(6, 8).head(4, 0).cock(-13), Ease.SMOOTH).hold(10).to(15, REST, Ease.SMOOTH));
        put(ArmPose.MIND_DUCK, Beats.from(square(12, 0, 0)).to(2, BodyPose.torso(30, 6, 0).stand(3.8, -3.6, 3.8, 3.8).head(-16, 0), Ease.SNAP).hold(8).to(13, REST, Ease.SMOOTH));

        // ---- The strings
        // Forward, and then there's nobody holding their head up.
        put(ArmPose.MIND_STEP_IN, Beats.from(BodyPose.torso(9, 14, 0).hips(0, 1).stand(1, -5, 1.2, 4).aim(1, 1)).to(3, BodyPose.torso(16, 0, 0).hips(0, 1.8).stand(1.2, -6, 1.4, 5).head(-4, 0).aim(1, 1), Ease.DRIVE)
                .to(8, BodyPose.torso(13, 0, 3).hips(0, 0).stand(1.6, -2.6, 1.8, 2.6).head(26, .3).cock(9), Ease.SMOOTH));
        BodyPose strings = BodyPose.torso(9, 0, 0).hips(0, -.4).stand(2, -3.6, 2, 3.4).head(-2, 0);
        put(ArmPose.MIND_ARMS_LENGTH, Beats.from(BodyPose.torso(4, 0, 0).stand(1.8, -3, 1.8, 3)).to(4, strings, Ease.SMOOTH));
        put(ArmPose.MIND_STRING_BLOW, Beats.from(BodyPose.torso(2, -18, -6).hips(0, -.6).stand(2, -3.6, 2, 3.4).head(-2, 0)).to(2, BodyPose.torso(16, 22, 8).hips(0, .8).stand(2, -4.4, 2, 4).head(-4, 0), Ease.DRIVE).hold(4).to(8, strings, Ease.SMOOTH));
        put(ArmPose.MIND_WINGS, Beats.from(BodyPose.torso(2, 0, 0)).to(3, BodyPose.torso(13, 0, 0).head(-12, 0).cock(6), Ease.SMOOTH).hold(12).to(15, BodyPose.torso(4, 0, 0), Ease.SMOOTH));
        // Off it goes, still running, and they're not in it.
        put(ArmPose.MIND_ON_YOU_GO, Beats.from(BodyPose.torso(16, 0, 0).head(-8, 0).aim(1, 1)).hold(1.5F).to(5, BodyPose.torso(-6, 0, 0).head(4, 0).cock(11), Ease.SMOOTH).hold(10).to(15, BodyPose.torso(4, 0, 0), Ease.SMOOTH));
        put(ArmPose.MIND_LET_GO, Beats.from(strings).to(2.5F, BodyPose.torso(-6, 0, 0).hips(0, -.6).stand(1.8, -3, 1.8, 3).head(-3, 0).cock(14), Ease.SNAP).hold(8).to(13, REST, Ease.SMOOTH));
        put(ArmPose.MIND_ONE_SECOND, Beats.from(easy(1, 6)).to(OVER, BodyPose.torso(2, 20, 2).hips(0, .4).stand(.8, -4, 1.1, 3).head(-3, 0).cock(-16).aim(1, 0), Ease.SNAP).hold(9).to(13, REST, Ease.SMOOTH));
        put(ArmPose.MIND_EVERYONE, Beats.from(square(13, 0, 0).head(18, 0)).hold(2).to(5, BodyPose.torso(-17, 0, 0).hips(0, .5).lift(.4).stand(2.6, -2.8, 2.6, 2.8).head(-15, 0), Ease.SNAP).hold(16).to(23, REST, Ease.SMOOTH));

        // ---- Two Fingers
        put(ArmPose.MIND_TAP, Beats.from(BodyPose.torso(4, 30, 3).hips(0, 1.3).stand(.8, -6, 1, 5).aim(1, 0)).hold(1.5F).to(4, BodyPose.torso(1, 14, 1).hips(0, .4).stand(.8, -5, 1, 4).cock(15).aim(1, 0), Ease.SMOOTH).to(9, REST, Ease.SMOOTH));
        put(ArmPose.MIND_PALM, Beats.from(BodyPose.torso(11, 34, 5).hips(.2, 1.9).stand(1, -6.8, 1.2, 5.8).aim(1, 0)).hold(3).to(6, BodyPose.torso(5, 20, 2).hips(0, .8).stand(1, -5.4, 1.2, 4.6).cock(10).aim(1, 0), Ease.SMOOTH).to(10, REST, Ease.SMOOTH));
        // Its own hand, turned over and given back to it.
        put(ArmPose.MIND_WRIST, Beats.from(BodyPose.torso(9, -18, -5).hips(0, 1).stand(1, -4.6, 1.2, 4).aim(1, 1)).hold(1).to(4, BodyPose.torso(6, 28, 17).hips(.7, .2).stand(2, -5, 1.4, 4).head(-2, 0).cock(-12).aim(.4, .4), Ease.DRIVE)
                .hold(7).to(13, REST, Ease.SMOOTH));
        // Right in, at its ear.
        put(ArmPose.MIND_WORD, Beats.from(BodyPose.torso(17, 14, 10).hips(.2, 1.4).stand(1, -5.6, 1.2, 4.6).head(-6, 0)).to(1.5F, BodyPose.torso(27, 22, 17).hips(.4, 2.2).stand(1, -7.2, 1.2, 6.2).head(-15, 0).cock(14), Ease.DRIVE).hold(6.5F)
                .to(12, REST, Ease.SMOOTH));

        // ---- What they had already, and what the Supers and the skills still use
        put(ArmPose.TELE_READ, Beats.from(easy(1, 2)).to(LIFTED, easy(4, 6).head(10, 0).cock(12), Ease.SMOOTH).to(FIXED, easy(3, 8).head(-3, 0).cock(20), Ease.SMOOTH));
        /* Fingers at both temples, chin down, eyes closed: listening, and staying there. */
        put(ArmPose.TELE_LISTEN, Beats.from(square(2, 0, 0)).to(LIFTED, square(6, 0, 0).head(17, 0).cock(9), Ease.SMOOTH));
        // A palm passed slowly before the eyes, the head turning with it, back through time.
        put(ArmPose.TELE_MEMORY, Beats.from(easy(4, 14).head(6, .5).cock(10)).to(SWEPT, easy(4, -14).head(6, .5).cock(-10), Ease.SMOOTH));
        // An inch nearer, never a step.
        put(ArmPose.TELE_PERSUADE, Beats.from(easy(1, 2)).to(REACHED, BodyPose.torso(7, 14, 2).hips(0, .5).stand(1, -4.8, 1.2, 3.8).head(0, 0).cock(14).aim(1, 0), Ease.SMOOTH));
        /* Two fingers raised beside the head, the head tipped to them; then a sharp point, the head up on it. */
        put(ArmPose.TELE_COMMAND, Beats.from(square(2, 0, 0)).to(POINTING, square(1, -10, -1).head(6, .2).cock(15), Ease.SMOOTH)
                .to(POINTED, BodyPose.torso(6, 22, 3).hips(0, .7).stand(1.2, -5.2, 1.3, 4.2).head(-3, 0).aim(1, 0), Ease.SNAP).hold(8).to(12, REST, Ease.SMOOTH));
        // Palms raised with the chin up, then out to every friend, the chest opening.
        put(ArmPose.TELE_HIVE, Beats.from(square(2, 0, 0)).to(RAISED, square(-4, 0, 0).head(-10, 0), Ease.SMOOTH).hold(OPENING).to(OPENED, BodyPose.torso(-11, 0, 0).stand(2.5, -3, 2.5, 3).head(-6, 0).cock(9), Ease.SMOOTH));
        put(ArmPose.TELE_PUPPET, Beats.from(BodyPose.torso(4, 0, 0).stand(1.8, -3, 1.8, 3)).to(LIFTED, BodyPose.torso(11, 0, 0).hips(0, -.4).stand(2.2, -4, 2.2, 3.6).head(-1, 0).cock(6), Ease.SMOOTH));
        // Something small, turned over and over in front of them, and the head bowed to it.
        put(ArmPose.TELE_WEAVE, Beats.from(easy(2, 0)).to(LIFTED, easy(6, 0).head(12, 0).cock(16), Ease.SMOOTH));
        /*
         * The first time: every mind near at once, fingers at both temples, folding under the voices and shaking harder;
         * then the head thrown back and the arms flung open as it breaks through, and held.
         */
        put(ArmPose.TELE_AWAKEN, Beats.from(BodyPose.torso(8, 0, 0).stand(2, -3.5, 2, 3).head(14, 0))
                .to(20, BodyPose.torso(25, -10, -5).stand(3, -3, 3, 3).head(20, .5), Ease.SMOOTH).hold(AWAKENED)
                .to(AWAKENED + 2, BodyPose.torso(-18, 0, 0).hips(0, .4).lift(.8).stand(2.5, -3, 2.5, 3).head(-16, 0), Ease.SNAP));
    }

    private TeleMotion() {}

    /** Whether it's one side of the world's rather than their main hand's: a left-hander's is turned round ({@code Gestures.body}). */
    public static boolean sided(ArmPose pose) { return pose == ArmPose.MIND_LEAN_LEFT || pose == ArmPose.MIND_LEAN_RIGHT; }

    /** A slow breath (the only thing that moves once a telepath has fixed on a mind), faded in from {@code from}. */
    private static BodyPose breathing(BodyPose shape, float age, float from) {
        return shape.sway(Beats.wave(age, BREATH, 1.2) * Beats.settled(age, from), 0, 0, 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        if (pose == ArmPose.MIND_LEAN_LEFT) return BODIES.get(ArmPose.MIND_LEAN_RIGHT).at(age).mirrored();
        Beats beats = BODIES.get(pose);
        if (beats == null) return BodyPose.NONE;
        BodyPose at = beats.at(age);
        return switch (pose) {
            case TELE_READ -> breathing(at, age, FIXED);
            case MIND_DEEP, TELE_LISTEN, MIND_OFFER -> breathing(at, age, LIFTED);
            case TELE_PERSUADE -> breathing(at, age, REACHED);
            // The shoulders do what the puppet's do: one, and then the other.
            case MIND_ARMS_LENGTH, TELE_PUPPET -> {
                float on = Beats.settled(age, LIFTED);
                yield at.sway(Beats.wave(age, STEP, 1.4) * on, Beats.wave(age, STEP * 2, 7) * on, Beats.wave(age, STEP * 2, 4) * on, Beats.wave(age, STEP * 2, .4) * on, 0);
            }
            case MIND_WINGS -> at.sway(Beats.wave(age, 5, 2.5) * Beats.settled(age, 2), 0, 0, 0, 0);
            case MIND_PRESS_IN -> at.sway(0, Beats.wave(age, 2.4F, .8) * Beats.settled(age, 4) * (1 - Beats.between(age, 10, 13)), 0, 0, 0);
            // They can't tell which of it's theirs.
            case MIND_NOISE -> at.sway(Beats.wave(age, 7.3F, 3) * Beats.settled(age, 3), Beats.wave(age, 11, 8) * Beats.settled(age, 3), Beats.wave(age, 5.1F, 3) * Beats.settled(age, 3), Beats.wave(age, 11, .6) * Beats.settled(age, 3), 0);
            // The hands circle and the shoulders follow them, just.
            case TELE_WEAVE -> at.sway(0, Beats.wave(age, 14, 3) * Beats.settled(age, LIFTED), 0, 0, 0);
            case TELE_AWAKEN -> {
                if (age >= AWAKENED) yield at;
                double shake = (.3 + 1.4 * Beats.between(age, 0, AWAKENED)) * Beats.settled(age, 0);
                yield at.sway(Beats.wave(age, 1.8F, shake), 0, Beats.wave(age, 2.6F, shake * .6), 0, 0);
            }
            default -> at;
        };
    }
}
