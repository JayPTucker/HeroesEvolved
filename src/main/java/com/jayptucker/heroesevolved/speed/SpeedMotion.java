package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a speedster's body moves: still, then already somewhere else. There is almost nothing before a move (one low,
 * forward coil on the toes and hips), the body has already arrived when it lands, and it leans hard against its own
 * stop. Her arms are in {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. The skids lean
 * the whole model in {@code FightingStylePoseRenderer} and are left there. How to design one is in the animation skill.
 *
 * <p>Wind Arms is shared with Flight's Ultimate, whose wind is made the same way: braced, leaning into it.
 */
public final class SpeedMotion {
    /** A strike: already through the target on the press, leaning hard against the stop by here, steady by here. */
    public static final float ARRIVED = 1, STOPPED = 4, STEADY = 9;
    /** A throw: cocked until here, whipped through by here (Lightning Throw leaves on the press). */
    public static final float COCKED = .4F, WHIPPED = 2;
    /** The guard bounces on the toes once every this many ticks. */
    public static final float BOUNCE = 7;
    /** The split's mirage flickers for this long. */
    public static final float FLICKER = 12;
    /** Wind Arms' hands go round once every this many ticks. */
    public static final float CIRCLE = 3.3F;

    /** Low on the toes, weight forward, chin down behind the fists: the one coil before anything happens. */
    private static final BodyPose GUARD = BodyPose.torso(10, -12, 0).hips(0, .4).stand(1.8, -4, 1.8, 3).head(8, 0);

    /** Already through the target, the body stretched long behind the fist; then thrown back against its own stop. */
    private static final Beats LUNGE = Beats
            .from(BodyPose.torso(18, 28, 4).hips(0, 1.6).stand(.5, -7, .5, 6).head(-6, 0).aim(1, 0))
            .hold(ARRIVED)
            .to(STOPPED, BodyPose.torso(4, 18, 2).hips(0, -.8).stand(.5, -7, .5, 6.5).head(-2, 0).aim(1, 0), Ease.SNAP)
            .to(STEADY, BodyPose.torso(6, 12, 0).stand(.5, -5, .5, 4.5).aim(1, 0), Ease.SMOOTH);

    private static final BodyPose SPLIT = BodyPose.torso(6, 0, 0).stand(1.5, -2, 1.5, 2).head(4, 0);

    /** Cocked back over the shoulder and turned away, then the whole body whips through under the arm. */
    private static final Beats THROW = Beats
            .from(BodyPose.torso(-6, -30, -6).hips(0, -.6).stand(1, -5, 1, 4).aim(1, 0))
            .hold(COCKED)
            .to(WHIPPED, BodyPose.torso(16, 30, 6).hips(0, 1.4).stand(1, -5.5, 1, 4.5).head(-2, 0).aim(1, 0), Ease.DRIVE)
            .to(WHIPPED + 1, BodyPose.torso(18, 33, 7).hips(0, 1.5).stand(1, -5.6, 1, 4.6).head(-3, 0).aim(1, 0), Ease.SNAP)
            .to(10, BodyPose.torso(8, 16, 2).stand(1, -5, 1, 4).aim(1, 0), Ease.SMOOTH);

    /** Leaning into the run, toward the passenger her arm is round. The legs are the run's. */
    private static final BodyPose ESCORT = BodyPose.torso(12, 0, 6).hips(.5, 0).head(-4, 0);

    /** Perfectly still while the world crawls: no breath, no sway. */
    private static final BodyPose STILL = BodyPose.torso(2, 0, 0).head(3, 0);

    /** Braced and leaning into the wind her hands are making. */
    private static final BodyPose WIND = BodyPose.torso(10, 0, 0).hips(0, .6).stand(2, -4.5, 2, 3.5).head(-2, 0).aim(1, 1);

    private SpeedMotion() {}

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            // Light on the toes: the whole body bobs with the fists.
            case SPEED_GUARD -> GUARD.lift(Math.max(0, Beats.wave(age, BOUNCE, .6)));
            case SPEED_LUNGE -> LUNGE.at(age);
            // The mirage tearing loose: she flickers between turns faster than the eye.
            case SPEED_SPLIT -> SPLIT.sway(0, age < FLICKER ? Beats.wave(age, 1, 10) * (1 - age / FLICKER) : 0, 0, 0, 0);
            case SPEED_THROW -> THROW.at(age);
            case SPEED_ESCORT -> ESCORT;
            case SPEED_STILL -> STILL;
            case WIND_ARMS -> WIND.sway(Beats.wave(age, CIRCLE, 1), 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
