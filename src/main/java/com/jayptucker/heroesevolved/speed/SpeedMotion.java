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
    /** Her fists pump once every this many ticks in a flurry (both arms and the shoulders read it). */
    public static final float PUMP = (float) (2 * Math.PI / 3.1);
    /** Her awakening: set and still until here (the awakening's charge, in ticks), then already gone. */
    public static final int AWAKENED = 16;
    /** Wind Arms' hands go round once every this many ticks. */
    public static final float CIRCLE = 3.3F;
    /** Up a wall (speed/WallRun): the legs and fists go round once every this many ticks, a footfall each half. */
    public static final float WALL_STRIDE = 4;
    /** How far the whole body leans out from the wall it runs up, feet on the face (degrees; drawn by
     *  {@code FightingStylePoseRenderer}, which keeps the feet on the wall). */
    public static final float WALL_LEAN = 50;
    /** Over the top: the hand is on the lip by here, the legs swung through by here, running again by here. */
    public static final float PLANTED = 2, THROUGH = 4.5F, LANDED = 8;
    /** Off the wall: thrown back, tucked by here, round and opening by here. */
    public static final float TUCKED = 2.5F, FLIPPED = 9;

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

    /** Low and square behind the fists; the shoulders snap round with each one, so the hips drive the blows. */
    private static final BodyPose FLURRY = BodyPose.torso(12, 0, 0).hips(0, .8).stand(1.8, -4.5, 1.8, 3.5).head(6, 0);

    /** Leaning back into the slide, chin down to watch under it. The legs and the drop are the slide's own. */
    private static final BodyPose SLIDE = BodyPose.torso(-20, 10, 0).head(14, .3);

    /** The other fist after the lunge: thrown further through, everything behind it, then stopped harder. */
    private static final Beats CROSS = Beats
            .from(BodyPose.torso(22, 34, 6).hips(0, 1.8).stand(.5, -8, .5, 7).head(-8, 0).aim(1, 0))
            .hold(ARRIVED)
            .to(STOPPED, BodyPose.torso(2, 20, 2).hips(0, -1.2).stand(.5, -8, .5, 7.4).head(-2, 0).aim(1, 0), Ease.SNAP)
            .to(STEADY + 2, BodyPose.torso(6, 12, 0).stand(.5, -6, .5, 5).aim(1, 0), Ease.SMOOTH);

    /** A sprinter's set, perfectly still; then stretched long and already gone; then leaning hard against the stop. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, 0, 0).head(0, 0))
            .to(AWAKENED - 4, BodyPose.torso(36, 0, 0).hips(0, -.6).stand(1.5, -7.5, 1.5, 5).head(-16, .15), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 1.5F, BodyPose.torso(28, 0, 0).hips(0, 2.4).stand(.5, -9, .5, 4).head(-12, .1), Ease.SNAP)
            .to(AWAKENED + 5, BodyPose.torso(-12, 0, 0).hips(0, -1.4).stand(1, -6, 1, 6).head(-2, .1), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(4, 0, 0).stand(1, -5, 1, 4.5).head(0, .1), Ease.SMOOTH);

    /** Up the wall: folded at the waist into the climb over legs that lean out from the wall, the chin up. */
    private static final BodyPose WALL = BodyPose.torso(24, 0, 0).head(-6, 0);

    /** Over the top: bent hard over the hand slapped on the lip, turned toward it, then up and running. */
    private static final Beats VAULT = Beats
            .from(BodyPose.torso(24, 0, 0).head(-6, 0))
            .to(PLANTED, BodyPose.torso(40, 16, 6).head(-26, .2), Ease.SNAP)
            .to(THROUGH, BodyPose.torso(22, 8, 2).head(-12, .1), Ease.SMOOTH)
            .to(LANDED, BodyPose.torso(8, 0, 0).head(-2, 0), Ease.SMOOTH);

    /** Off the wall: thrown open by the kick, tucked tight round the flip, opened out to land. */
    private static final Beats FLIP = Beats
            .from(BodyPose.torso(-14, 0, 0).head(-18, 0))
            .to(TUCKED, BodyPose.torso(36, 0, 0).head(24, .3), Ease.SNAP)
            .to(FLIPPED - 1, BodyPose.torso(30, 0, 0).head(18, .3), Ease.SMOOTH)
            .to(FLIPPED + 4, BodyPose.torso(6, 0, 0).head(2, 0), Ease.SMOOTH);

    private SpeedMotion() {}

    /** How far through its stride a wall run is: -1 to 1, the main leg up (and the main fist back) at 1. */
    public static float wallStride(float age) { return (float) Beats.wave(age, WALL_STRIDE, 1); }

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
            // In step with the arms: the main shoulder comes forward with the main fist.
            case SPEED_FLURRY -> FLURRY.sway(0, Beats.wave(age, PUMP, 14) * Beats.move(age, 0, 1, Ease.SMOOTH), 0, 0, 0);
            case SPEED_SLIDE -> SLIDE;
            case SPEED_CROSS -> CROSS.at(age).mirrored();
            case SPEED_AWAKEN -> AWAKEN.at(age);
            // The shoulders turn with the pumping fists, against the legs.
            case SPEED_WALL_RUN -> WALL.sway(0, -7 * wallStride(age), 0, 0, 0);
            case SPEED_WALL_VAULT -> VAULT.at(age);
            case SPEED_WALL_FLIP -> FLIP.at(age);
            default -> BodyPose.NONE;
        };
    }
}
