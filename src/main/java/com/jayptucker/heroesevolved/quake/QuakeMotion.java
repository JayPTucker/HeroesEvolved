package com.jayptucker.heroesevolved.quake;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How Quake's body moves: someone bracing against a force as big as they are. It comes up from the feet, drives through
 * the hips into the hand, and pushes her back half a step, where she braces. Her arms are in {@code PowerArmPoses} and
 * {@code FirstPersonArmGeometry}, on the beats below. How to design one is in the animation skill.
 *
 * <p>Most of her moves act on the key press, so they have no wind-up: the drama is in the strike and what it does to
 * her. Only the Seismic Lance, which the server lands {@link QuakeGeometry#LANCE_DELAY} ticks later, can coil first.
 *
 * <p>The legs have no knees, so in a deep lunge the hips stay midway between the feet: moved toward either foot, they
 * lift the other one off the ground. The shapes that put a fist on the ground were worked out to reach it.
 */
public final class QuakeMotion {
    /** A palm's blast: driven until here, knocked back by here, braced by here. */
    public static final float THRUST = 1.2F, KNOCKED = 3, BRACED = 6.5F;
    /** Fists into the ground: raised until here, landed here. The crack is already running, so they come down at once. */
    public static final float RAISED = .6F, SLAM = 2;
    /** Both palms swept up from the ground. */
    public static final float SWEPT = 2.2F;
    /** The Seismic Lance: coiled, then struck as its column bursts up. */
    public static final float COILED = QuakeGeometry.LANCE_DELAY - 2, STRUCK = QuakeGeometry.LANCE_DELAY;
    /** The shell: arms crossed until here, flung open by here, as the rings finish fading in. */
    public static final float CROSSED = .8F, FLUNG = 2.2F;
    /** The stomp: the foot comes up by here, and lands here. */
    public static final float LIFTED = 1.4F, STOMPED = QuakeFinishers.FAULT_STOMP;
    /** A written fault: how long the hand takes to trail across. */
    public static final float WRITTEN = 12;
    /** Her awakening: the tremor builds until here, when it lets go (the awakening's charge, in ticks). */
    public static final int AWAKENED = 60;
    /** Resonate hurts its target this often, and each pulse rocks her. */
    public static final float PULSE = 10;

    private static final Beats PALM = Beats
            .from(BodyPose.torso(11, 32, 5).hips(0, .8).stand(0, -5.5, 1, 6).head(0, .1).aim(1, 0))
            .hold(THRUST)
            .to(KNOCKED, BodyPose.torso(-13, 10, 2).hips(0, -1.6).stand(1, -8, 1, 4).head(3, .2).aim(1, 0), Ease.SNAP)
            .to(BRACED, BodyPose.torso(6, 15, 3).hips(0, -.5).stand(1, -7, 1, 5).head(0, .1).aim(1, 0), Ease.SMOOTH);

    private static final Beats TUNE = Beats
            .from(BodyPose.torso(5, -4, 3).hips(0, -1.6).stand(1, 5, 1.5, -5).head(2, .1).aim(1, 1))
            .to(6, BodyPose.torso(9, -5, 4).hips(0, -1).stand(1.5, 5.5, 1.5, -5.5).head(2, .1).aim(1, 1), Ease.SMOOTH)
            .to(55, BodyPose.torso(17, -7, 6).hips(0, -1).stand(2, 7.5, 2, -7.5).head(5, .1).aim(1, 1), Ease.SMOOTH);

    private static final Beats CLENCH = Beats
            .from(BodyPose.torso(31, -30, 10).hips(0, -.6).stand(2, -6.5, 2.5, 6).head(4, .2))
            .hold(1.4F)
            .to(4.5F, BodyPose.torso(23, -23, 7).hips(0, -.3).stand(2, -6, 2.5, 5.5).head(0, .15), Ease.SMOOTH);

    private static final Beats PUNCH_DOWN = Beats
            .from(BodyPose.torso(-16, -28, -7).hips(0, -1).stand(1, -4, 1, 2).head(-2, .2).aim(1, 0))
            .hold(RAISED)
            .to(SLAM, BodyPose.torso(61, 41, 14).stand(1, -8, 1, 8).head(14, .5).aim(1, 0), Ease.DRIVE)
            .to(2.7F, BodyPose.torso(63, 42, 15).stand(1, -8.3, 1, 8.3).head(16, .5).aim(1, 0), Ease.SNAP)
            .to(4.5F, BodyPose.torso(58, 38, 14).hips(0, -.4).stand(1, -8.4, 1, 7.8).head(-2, .25).aim(1, 0), Ease.SNAP)
            .to(8, BodyPose.torso(60, 40, 14).stand(1, -8.3, 1, 8).head(0, .3).aim(1, 0), Ease.SMOOTH);

    private static final Beats AFTERSHOCK = Beats
            .from(BodyPose.torso(-19, 5, 0).hips(0, -.8).stand(2, -3, 2, 3).head(-4, .2).aim(1, 1))
            .hold(RAISED)
            .to(SLAM, BodyPose.torso(75, 8, 4).stand(2, -8, 2, 8).head(16, .5).aim(1, 1), Ease.DRIVE)
            .to(2.8F, BodyPose.torso(77, 8, 4).stand(2, -8.4, 2, 8.4).head(18, .5).aim(1, 1), Ease.SNAP)
            .to(5, BodyPose.torso(71, 7, 3).hips(0, -.4).stand(2, -8.4, 2, 7.9).head(-4, .25).aim(1, 1), Ease.SNAP)
            .to(9, BodyPose.torso(74, 8, 4).stand(2, -8.3, 2, 8.2).head(2, .35).aim(1, 1), Ease.SMOOTH);

    private static final Beats UPHEAVAL = Beats
            .from(BodyPose.torso(34, -12, 4).stand(3, -6.5, 3, 6.5).head(8, .35))
            .to(SWEPT, BodyPose.torso(-22, 14, -3).hips(0, .4).lift(1.6).stand(2, -3, 2, 3).head(-6, .3), Ease.SNAP)
            .to(3.4F, BodyPose.torso(-24, 15, -3).hips(0, .2).lift(1.9).stand(2, -3, 2, 3).head(-8, .3), Ease.SMOOTH)
            .to(6, BodyPose.torso(-9, 8, 0).hips(0, -1.2).stand(2, -6.5, 2, 4).head(-2, .2), Ease.SMOOTH)
            .to(10, BodyPose.torso(-3, 6, 0).hips(0, -.5).stand(2, -6, 2, 4.5).head(0, .15), Ease.SMOOTH);

    private static final Beats BEAM = Beats
            .from(BodyPose.torso(-7, 8, 0).hips(0, -1.8).stand(1.5, -8, 1.5, 5).head(2, .15).aim(1, 1))
            .hold(1.2F)
            .to(7, BodyPose.torso(19, 9, 2).stand(1.5, -7.5, 1.5, 7).head(0, .1).aim(1, 1), Ease.SMOOTH)
            .to(70, BodyPose.torso(26, 10, 3).stand(2, -8.4, 2, 8).head(2, .1).aim(1, 1), Ease.SMOOTH);

    private static final Beats RUMBLE = Beats
            .from(BodyPose.torso(17, 0, 0).stand(6.2, 2, 6.2, -2).head(8, .3))
            .to(36, BodyPose.torso(27, 0, 0).stand(8, 2, 8, -2).head(8, .25), Ease.SMOOTH);

    /** Only ever made crouching, which halves the fold: what is left puts her hand on the ground. It ends as she stands. */
    private static final Beats FEEL = Beats
            .from(BodyPose.torso(28, 4, 3).head(4, .2).aim(1, 0))
            .to(5, BodyPose.torso(76, 14, 9).head(12, .35).aim(1, 0), Ease.SMOOTH);

    private static final Beats FRACTURED = Beats
            .from(BodyPose.torso(36, -17, -10).hips(0, -1).stand(2.5, -5.5, 2, 3).head(24, .65))
            .hold(3)
            .to(10, BodyPose.torso(23, -9, -6).hips(0, -.8).stand(2.5, -4.5, 2, 2.5).head(17, .55), Ease.SMOOTH)
            .to(34, BodyPose.torso(16, -5, -4).hips(0, -.4).stand(2, -3, 2, 2).head(10, .45), Ease.SMOOTH);

    private static final Beats UPPERCUT = Beats
            .from(BodyPose.torso(26, -24, 9).hips(.4, -.3).stand(3, -5.5, 3, 4.5).head(-2, .15).aim(1, 0))
            .to(COILED, BodyPose.torso(43, -36, 14).hips(.6, -.4).stand(3.5, -7, 3.5, 6).head(-4, .15).aim(1, 0), Ease.SMOOTH)
            .to(STRUCK, BodyPose.torso(-15, 37, -6).hips(0, .8).lift(2).stand(0, -3, 0, 2).head(-6, .2).aim(1, 0), Ease.DRIVE)
            .to(STRUCK + 1, BodyPose.torso(-19, 41, -7).hips(0, .8).lift(2.8).stand(0, -3, 0, 2).head(-9, .2).aim(1, 0), Ease.SNAP)
            .to(STRUCK + 4, BodyPose.torso(-7, 24, -3).hips(0, -1).stand(1, -6.5, 1, 3.5).head(-2, .15).aim(1, 0), Ease.SMOOTH)
            .to(STRUCK + 7, BodyPose.torso(3, 16, 0).hips(0, -.5).stand(1, -6, 1, 4.5).head(0, .1).aim(1, 0), Ease.SMOOTH);

    private static final Beats TRACE = Beats
            .from(BodyPose.torso(65, 4, 17).hips(.5, 0).stand(8, 3, 8, -3).head(10, .4).aim(1, 0))
            .to(WRITTEN, BodyPose.torso(67, 35, 14).hips(-.5, 0).stand(8, 3, 8, -3).head(6, .4).aim(1, 0), Ease.SMOOTH)
            .to(16, BodyPose.torso(44, 24, 8).hips(-.3, 0).stand(6.5, 3, 6.5, -3).head(0, .25).aim(1, 0), Ease.SMOOTH);

    private static final Beats SHELL = Beats
            .from(BodyPose.torso(28, -6, 0).stand(1, -3, 1, 3).head(14, .3))
            .hold(CROSSED)
            .to(FLUNG, BodyPose.torso(-17, 9, -2).stand(5.5, -4, 5.5, 4).head(-6, .25), Ease.SNAP)
            .to(7, BodyPose.torso(2, 7, 0).stand(5.5, -4.5, 5.5, 4.5).head(0, .1), Ease.SMOOTH);

    private static final Beats BRACE = Beats
            .from(BodyPose.torso(15, 10, 0).hips(0, -1).stand(2, -6.5, 2, 5).head(10, .2))
            .to(6, BodyPose.torso(21, 12, 2).hips(0, -.6).stand(2, -7.5, 2, 6.5).head(8, .2), Ease.SMOOTH);

    private static final Beats RELEASE = Beats
            .from(BodyPose.torso(23, 8, 2).hips(0, .4).stand(1, -8, 1, 8.4).head(2, .1).aim(1, 1))
            .hold(THRUST)
            .to(KNOCKED + .4F, BodyPose.torso(-17, 5, 0).hips(0, -1.8).stand(2, -9, 2, 4).head(4, .25).aim(1, 1), Ease.SNAP)
            .to(8, BodyPose.torso(7, 7, 0).hips(0, -.4).stand(1.5, -7.5, 1.5, 6).head(0, .1).aim(1, 1), Ease.SMOOTH);

    private static final Beats DASH = Beats
            .from(BodyPose.torso(38, 8, 5).hips(0, .6).stand(1, -7, 1, 7).head(-6, .2))
            .hold(3)
            .to(11, BodyPose.torso(20, 4, 2).stand(1, -5, 1, 5).head(0, .1), Ease.SMOOTH);

    private static final Beats TOUCH = Beats
            .from(BodyPose.torso(7, 15, 2).stand(1, 4, 1, -4).head(2, .1).aim(1, 0))
            .to(5, BodyPose.torso(15, 22, 4).hips(0, .3).stand(1.5, 5.8, 1.5, -5.5).head(6, .15).aim(1, 0), Ease.SMOOTH);

    private static final Beats ROOT = Beats
            .from(BodyPose.torso(-9, -8, -8).hips(-.8, 0).stand(0, 8, 0, 0).head(2, .2))
            .to(LIFTED, BodyPose.torso(-12, -10, -9).hips(-1, 0).stand(0, 9.6, 0, 0).head(4, .2), Ease.SNAP)
            .to(STOMPED, BodyPose.torso(29, 11, 7).hips(.3, .2).stand(6, 4, 6, -4).head(12, .4), Ease.DRIVE)
            .to(STOMPED + 1, BodyPose.torso(31, 12, 7).hips(.3, .2).stand(6.6, 4, 6.6, -4).head(14, .4), Ease.SNAP)
            .to(STOMPED + 4, BodyPose.torso(15, 7, 3).stand(6.6, 3.5, 6.6, -3.5).head(0, .15), Ease.SMOOTH);

    /** Both palms fire forward and the blast throws her back and up: arched away from it, chin down, watching. */
    private static final Beats RECOIL = Beats
            .from(BodyPose.torso(-4, 4, 0).head(4, .2).aim(1, 1))
            .to(1.5F, BodyPose.torso(-24, 6, -2).head(16, .4).aim(1, 1), Ease.SNAP)
            .to(8, BodyPose.torso(-6, 3, 0).head(6, .2).aim(1, 1), Ease.SMOOTH);

    /**
     * Her first tremor: it starts in her hands, she hunches round them and sinks as it builds, then it lets go and
     * throws her open and up onto her toes, and pushes her back half a step. She ends looking at her hands.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(6, 0, 0).head(10, .3))
            .to(22, BodyPose.torso(14, -6, -3).hips(0, -.5).stand(1.5, -2, 1.5, 2).head(16, .45), Ease.SMOOTH)
            .to(AWAKENED - 4, BodyPose.torso(25, -10, -5).hips(0, -.4).stand(3, -3, 3, 3).head(20, .5), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2.5F, BodyPose.torso(-24, 4, 0).lift(1.6).stand(3, -2, 3, 2).head(-14, .4), Ease.SNAP)
            .to(AWAKENED + 6, BodyPose.torso(-9, 3, 0).hips(0, -1.4).stand(2, -6, 2, 3).head(-2, .25), Ease.SMOOTH)
            .to(AWAKENED + 15, BodyPose.torso(10, 0, 0).hips(0, -.6).stand(2, -5, 2, 3).head(16, .45), Ease.SMOOTH);

    /** Her fall: arched back further and further, ready to hammer down. The legs are the fall's own. */
    private static final Beats PLUNGE = Beats
            .from(BodyPose.torso(-8, 4, 0).head(16, .2))
            .to(7, BodyPose.torso(-25, 6, 0).head(30, .35), Ease.SMOOTH);

    private static final BodyPose FLY = BodyPose.torso(-14, 7, 0).head(8, .3);

    private QuakeMotion() {}

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case QUAKE_PALM -> PALM.at(age);
            case QUAKE_PALM_OFF -> PALM.at(age).mirrored();
            case QUAKE_TUNE -> {
                // Each pulse that hurts the target knocks her back a little.
                float rock = rock(age);
                yield TUNE.at(age).sway(-6 * rock, 0, Beats.wave(age, 34, 1.2), 0, -.8 * rock);
            }
            case QUAKE_CLENCH -> CLENCH.at(age).sway(Beats.wave(age, 22, 1), 0, 0, 0, 0);
            case QUAKE_PUNCH_DOWN -> PUNCH_DOWN.at(age).sway(Beats.wave(age - 8, 26, 1) * Beats.settled(age, 8), 0, 0, 0, 0);
            case QUAKE_PLUNGE -> PLUNGE.at(age).sway(Beats.wave(age, 9, 1), 0, 0, 0, 0);
            case QUAKE_UPHEAVAL -> UPHEAVAL.at(age);
            case QUAKE_BEAM -> {
                // It pushes her back in waves, and she leans into each one.
                double push = Beats.wave(age - 7, 26, 1) * Beats.settled(age, 7);
                yield BEAM.at(age).sway(2.6 * push, 0, Beats.wave(age, 38, 1.4) * Beats.settled(age, 7), 0, .3 * push);
            }
            case QUAKE_FLY -> FLY.sway(Beats.wave(age, 24, 2), 0, Beats.wave(age, 33, 3), 0, 0);
            // Her weight rolls from foot to foot with the ground; both feet stay down.
            case QUAKE_RUMBLE -> RUMBLE.at(age).sway(Beats.wave(age, 11, 1.4), Beats.wave(age, 28, 5), Beats.wave(age, 14, 4.5), Beats.wave(age, 14, .35), 0);
            case QUAKE_AFTERSHOCK -> AFTERSHOCK.at(age);
            case QUAKE_FEEL -> FEEL.at(age).sway(Beats.wave(age, 30, .8), 0, 0, 0, 0);
            case QUAKE_FRACTURED -> FRACTURED.at(age).sway(Beats.wave(age, 18, 2.6), 0, Beats.wave(age, 44, 1.6), 0, 0);
            case QUAKE_UPPERCUT -> UPPERCUT.at(age);
            case QUAKE_TRACE -> TRACE.at(age);
            case QUAKE_SHELL -> {
                double hold = Beats.settled(age, 7);
                yield SHELL.at(age).sway(Beats.wave(age - 7, 23, 2.4) * hold, 0, Beats.wave(age - 7, 36, 2) * hold, 0, 0);
            }
            case QUAKE_BRACE -> BRACE.at(age).sway(Beats.wave(age, 28, 1.6), 0, 0, 0, 0);
            case QUAKE_RELEASE -> RELEASE.at(age);
            case QUAKE_DASH -> DASH.at(age);
            case QUAKE_TOUCH -> TOUCH.at(age).sway(Beats.wave(age, 12, .9), 0, 0, 0, 0);
            case QUAKE_RECOIL -> RECOIL.at(age);
            case QUAKE_AWAKEN -> {
                // An involuntary tremor, growing until it lets go: the one Quake move where shaking is the point.
                float build = Beats.move(age, 0, AWAKENED, Ease.DRIVE) * (age < AWAKENED ? 1 : 0);
                yield AWAKEN.at(age).sway(Beats.wave(age, 3, .4 + 2.2 * build), 0, Beats.wave(age, 4.3F, .3 + 1.8 * build), 0, 0);
            }
            case QUAKE_ROOT -> ROOT.at(age).sway(Beats.wave(age - 7, 28, 1.4) * Beats.settled(age, 7), 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }

    /** How hard the last pulse of a Resonate is rocking her, from 1 to 0. */
    public static float rock(float age) {
        return age < PULSE ? 0 : Beats.jolt(age % PULSE, 0, 6);
    }
}
