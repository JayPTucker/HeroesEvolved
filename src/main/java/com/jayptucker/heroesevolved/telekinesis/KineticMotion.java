package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a telekinetic's body moves: the hand is light but the thing is heavy. The hand shapes the grip, the far weight
 * pulls the body toward it, and the body sits back against it, always counterbalancing. Four families: the grip at a
 * distance (hold, pin, clench, catch, levitate, storm, skyfall: sitting back against the weight), the throw (fling,
 * slam, release, swat, hammer: the body follows the weight through), the pull (pluck, beckon, lift: pulled forward,
 * then hauling it in) and moving herself (backstep, sidestep, juggle). Her arms are in {@code KineticPoses},
 * {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's
 * references/shapes.md.
 */
public final class KineticMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.5F;
    /** A throw: cocked until here, whipped through by here (it leaves the hand on the press). */
    public static final float COCKED = .3F, WHIPPED = 1.5F;
    /** A pluck: reached out by here, yanked home by here. */
    public static final float REACHED = 2, YANKED = 6;
    /** Her style's lift: raised by here, held until the slam ({@link KineticStyle#LIFT_HANG}), slammed by here. */
    public static final float LIFTED = 3, HUNG = KineticStyle.LIFT_HANG, DROPPED = KineticStyle.LIFT_HANG + 2;
    /** The finisher's hammer: raised by here, brought down between these. */
    public static final float RAISED = 2.5F, FALLING = 3, FALLEN = 5;
    /** The storm gathers until here, then lifts. */
    public static final float GATHERED = KineticGeometry.STORM_GATHER;
    /** Skyfall hauls the foe up until here. */
    public static final float HAULED = KineticGeometry.SKYFALL_HAUL;
    /** Her awakening: things begin to rise round her until here (the awakening's charge, in ticks), then she lifts them all. */
    public static final int AWAKENED = 40;

    // The grip at a distance: pulled toward the weight, then sitting back against it.

    private static final Beats HOLD = Beats
            .from(BodyPose.torso(6, 14, 2).hips(0, .6).stand(1, -5, 1, 4).aim(1, 0))
            .to(6, BodyPose.torso(-8, 16, 0).hips(0, -1.2).stand(1.5, -5.5, 1.5, 4.5).head(4, .1).aim(1, 0), Ease.SMOOTH);

    private static final Beats PIN = Beats
            .from(BodyPose.torso(14, 20, 3).hips(0, 1.2).stand(1, -6, 1, 5).aim(1, 1))
            .hold(2)
            .to(6, BodyPose.torso(-6, 18, 0).hips(0, -1).stand(1.5, -6, 1.5, 5).head(2, .1).aim(1, 1), Ease.SMOOTH);

    /** The hand closes and the crush pulls her in over it. */
    private static final Beats CLENCH = Beats
            .from(BodyPose.torso(-4, 16, 0).hips(0, -1).stand(1.5, -6, 1.5, 5).aim(1, 1))
            .hold(1)
            .to(4, BodyPose.torso(12, 10, 2).hips(0, .6).stand(1.5, -6, 1.5, 5).head(8, .3).aim(1, 1), Ease.SNAP)
            .to(10, BodyPose.torso(4, 10, 0).stand(1.5, -5.5, 1.5, 4.5).head(2, .1).aim(1, 1), Ease.SMOOTH);

    private static final Beats CATCH = Beats
            .from(BodyPose.torso(-2, 0, 0).stand(1.5, -3, 1.5, 3).aim(1, 1))
            .to(3, BodyPose.torso(-10, 0, 0).hips(0, -.6).stand(2, -3.5, 2, 3).head(-6, .1).aim(1, 1), Ease.SMOOTH);

    /** Pressing down on the air beneath. Off the ground the legs are the float's. */
    private static final Beats LEVITATE = Beats
            .from(BodyPose.torso(2, 0, 0).stand(2, -2, 2, 2))
            .to(5, BodyPose.torso(8, 0, 0).stand(2.5, -2, 2.5, 2).head(6, .2), Ease.SMOOTH);

    /** Everything round her rises: she sinks back under the weight of all of it. */
    private static final Beats STORM = Beats
            .from(BodyPose.torso(-4, 0, 0).stand(3, -3, 3, 3))
            .to(GATHERED, BodyPose.torso(-18, 0, 0).hips(0, -.8).stand(4, -3, 4, 3).head(-14, .3), Ease.SMOOTH);

    /** One arm hauling the foe up into the sky, sinking lower and leaning back the higher it goes. */
    private static final Beats SKYFALL = Beats
            .from(BodyPose.torso(-8, -10, -6).hips(0, -.6).stand(2.5, -4, 2.5, 4).head(-12, .3).aim(1, 0))
            .to(HAULED, BodyPose.torso(-20, -12, -10).hips(0, -1.4).stand(3.5, -5, 3.5, 4.5).head(-20, .3).aim(1, 0), Ease.SMOOTH);

    // The throw: the body follows the weight through.

    private static final Beats FLING = Beats
            .from(BodyPose.torso(-6, -30, -6).hips(0, -.6).stand(1, -5, 1, 4).aim(1, 0))
            .hold(COCKED)
            .to(WHIPPED, BodyPose.torso(16, 30, 6).hips(0, 1.4).stand(1, -5.5, 1, 4.5).head(-2, .1).aim(1, 0), Ease.DRIVE)
            .to(10, BodyPose.torso(8, 16, 2).stand(1, -5, 1, 4).aim(1, 0), Ease.SMOOTH);

    /** From overhead, both fists pulled down hard: the whole body comes down with them. */
    private static final Beats SLAM = Beats
            .from(BodyPose.torso(-12, 0, 0).hips(0, -.6).stand(2, -4, 2, 4).head(-8, .2))
            .to(ARRIVED, BodyPose.torso(30, 0, 0).hips(0, 1).stand(2, -5.5, 2, 5).head(10, .3), Ease.DRIVE)
            .to(10, BodyPose.torso(10, 0, 0).stand(2, -4.5, 2, 4.5).head(2, .1), Ease.SMOOTH);

    /** Both palms pushed out, and the push throws her back. */
    private static final Beats RELEASE = Beats
            .from(BodyPose.torso(7, 0, 0).hips(0, 1.6).stand(.8, -4.5, .8, 3.8).head(-8, 0).aim(1, 1))
            .hold(ARRIVED)
            .to(4, BodyPose.torso(-6, 0, 0).hips(0, -.6).stand(.8, -4.5, .8, 3).head(-2, 0).aim(1, 1), Ease.SNAP)
            .to(10, BodyPose.torso(0, 0, 0).stand(.8, -4, .8, 3).aim(1, 1), Ease.SMOOTH);

    /** A hand flicked across the body: the shoulders whip round with it. */
    private static final Beats SWAT = Beats
            .from(BodyPose.torso(2, -20, -4).hips(-.4, 0).stand(1.5, -4, 1.5, 3))
            .to(1.2F, BodyPose.torso(8, 26, 4).hips(.6, .3).stand(1.5, -4.5, 1.5, 3.5).head(-2, .1), Ease.SNAP)
            .to(8, BodyPose.torso(2, 8, 0).stand(1.5, -4, 1.5, 3), Ease.SMOOTH);

    /** The tossed foe brought down from overhead: turned up to it, then everything down with the fists. */
    private static final Beats HAMMER = Beats
            .from(BodyPose.torso(-6, 0, 0).stand(2, -4, 2, 4).head(-6, .2))
            .to(RAISED, BodyPose.torso(-14, 0, 0).hips(0, -.6).stand(2, -4, 2, 4).head(-12, .2), Ease.SMOOTH)
            .hold(FALLING)
            .to(FALLEN, BodyPose.torso(34, 0, 0).hips(0, 1).stand(2, -5.5, 2, 5).head(10, .3), Ease.DRIVE)
            .to(12, BodyPose.torso(10, 0, 0).stand(2, -4.5, 2, 4.5).head(2, .1), Ease.SMOOTH);

    // The pull: drawn toward it, then hauling it in.

    private static final Beats PLUCK = Beats
            .from(BodyPose.torso(8, 14, 2).hips(0, .6).stand(1, -5.5, 1, 4.5).aim(1, 0))
            .to(REACHED, BodyPose.torso(12, 16, 3).hips(0, 1).stand(1, -6, 1, 5).aim(1, 0), Ease.SNAP)
            .hold(3)
            .to(YANKED, BodyPose.torso(-14, -18, -4).hips(0, -1.4).stand(1.5, -6.5, 1.5, 4).head(-4, .2).aim(1, 0), Ease.SNAP)
            .to(10, BodyPose.torso(-4, -6, 0).stand(1.5, -5, 1.5, 4).aim(1, 0), Ease.SMOOTH);

    private static final Beats BECKON = Beats
            .from(BodyPose.torso(4, 10, 0).stand(1, -4, 1, 3).aim(1, 0))
            .to(3, BodyPose.torso(8, 14, 2).hips(0, .6).stand(1, -4.5, 1, 3.5).aim(1, 0), Ease.SMOOTH)
            .to(10, BodyPose.torso(-6, 10, 0).hips(0, -.8).stand(1, -4.5, 1, 3.5).head(-2, .1).aim(1, 0), Ease.SMOOTH);

    /** A palm raised under something unseen: she sits back and looks up at it, then slams it down. */
    private static final Beats LIFT = Beats
            .from(BodyPose.torso(4, 8, 0).stand(1.5, -4, 1.5, 3))
            .to(LIFTED, BodyPose.torso(-14, 8, -2).hips(0, -1).stand(2, -4.5, 2, 3.5).head(-14, .3), Ease.SMOOTH)
            .hold(HUNG)
            .to(DROPPED, BodyPose.torso(24, 10, 4).hips(0, 1).stand(2, -5, 2, 4).head(8, .3), Ease.DRIVE)
            .to(DROPPED + 5, BodyPose.torso(6, 6, 0).stand(2, -4.5, 2, 3.5), Ease.SMOOTH);

    // Moving herself.

    /** Floated up and back on the mind alone: arched away. The legs are the float's. */
    private static final Beats BACKSTEP = Beats
            .from(BodyPose.torso(-6, 0, 0).head(-4, .2))
            .to(1.2F, BodyPose.torso(-16, 0, 0).head(-8, .2), Ease.SNAP)
            .to(10, BodyPose.torso(-4, 0, 0), Ease.SMOOTH);

    /** Shoved sideways by her own mind: low and quick. The legs are the dash's. */
    private static final Beats SIDESTEP = Beats
            .from(BodyPose.torso(6, 0, 0).head(2, .1))
            .to(1, BodyPose.torso(12, 0, 0).head(6, .2), Ease.SNAP)
            .to(9, BodyPose.torso(2, 0, 0), Ease.SMOOTH);

    private static final BodyPose JUGGLE = BodyPose.torso(4, 0, 0).stand(2, -3, 2, 3).head(6, .3).aim(1, 1);

    /**
     * Her first lift: one hand up, palm out, shaking as things round her begin to rise and she sinks back against them;
     * then both arms thrown up and wide and everything rises at once, which rocks her back onto her heels; then held.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(4, 10, 0).stand(1.5, -3, 1.5, 3).head(4, .2).aim(1, 0))
            .to(AWAKENED - 4, BodyPose.torso(-10, 14, -2).hips(0, -1).stand(2.5, -4.5, 2.5, 4).head(-6, .2).aim(1, 0), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-22, 0, 0).hips(0, -1.6).lift(.8).stand(3, -4, 3, 4).head(-16, 0), Ease.SNAP)
            .to(AWAKENED + 10, BodyPose.torso(-14, 0, 0).hips(0, -1).stand(3, -4, 3, 4).head(-12, 0), Ease.SMOOTH)
            .to(AWAKENED + 30, BodyPose.torso(-8, 0, 0).hips(0, -.6).stand(2.5, -4, 2.5, 4).head(-8, 0), Ease.SMOOTH);

    private KineticMotion() {}

    /** How high a juggled hand is flicked, from 0 to 1 (both arms and the body read it). */
    public static float flick(float age) { return Math.abs((float) Math.sin(age * .45F)); }

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            // Held: the far weight sways and she rides it.
            case KINETIC_HOLD -> HOLD.at(age).sway(Beats.wave(age, 24, 1.4) * Beats.settled(age, 6), 0, 0, 0, 0);
            case KINETIC_PIN -> PIN.at(age).sway(Beats.wave(age, 20, 1.2) * Beats.settled(age, 6), 0, 0, 0, 0);
            case KINETIC_CLENCH -> CLENCH.at(age);
            case KINETIC_CATCH -> CATCH.at(age).sway(Beats.wave(age, 26, 1.2) * Beats.settled(age, 3), 0, 0, 0, 0);
            case KINETIC_LEVITATE -> LEVITATE.at(age).sway(Beats.wave(age, 52, 1.6) * Beats.settled(age, 5), 0, 0, 0, 0);
            case KINETIC_STORM -> STORM.at(age).sway(Beats.wave(age, 3.1F, .8 * Beats.between(age, 0, GATHERED)), 0,
                    Beats.wave(age, 30, 1.5) * Beats.settled(age, GATHERED), 0, 0);
            case KINETIC_SKYFALL -> SKYFALL.at(age).sway(Beats.wave(age, 2.6F, .8 * Beats.between(age, 0, HAULED)), 0, 0, 0, 0);
            case KINETIC_FLING -> FLING.at(age);
            case KINETIC_SLAM -> SLAM.at(age);
            case KINETIC_RELEASE -> RELEASE.at(age);
            case KINETIC_SWAT -> SWAT.at(age);
            case KINETIC_SWAT_OFF -> SWAT.at(age).mirrored();
            case KINETIC_HAMMER -> HAMMER.at(age);
            case KINETIC_PLUCK -> PLUCK.at(age);
            case KINETIC_BECKON -> BECKON.at(age);
            case KINETIC_LIFT -> LIFT.at(age);
            case KINETIC_BACKSTEP -> BACKSTEP.at(age);
            case KINETIC_SIDESTEP -> SIDESTEP.at(age);
            // Each flick bobs her a little, as if tossing something.
            case KINETIC_JUGGLE -> JUGGLE.lift(.5 * flick(age));
            // Shaking as it builds, then holding everything up.
            case KINETIC_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3, .3 + 1.6 * Beats.between(age, 0, AWAKENED)) : 0,
                    0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
