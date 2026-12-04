package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a flyer's body moves within its flight: a body held up by the air, led by the chest. {@code FlightPoseRenderer}
 * already lays the whole body along the flight path and banks it; these gestures bend it inside that, at the waist and
 * the neck only, because in the air the legs are the flight's. Her arms (and trailing legs) are in
 * {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. How to design one is in the animation
 * skill.
 *
 * <p>The clap is also Pyrokinesis's Hearth finisher, on the ground: torso and head only, it suits both.
 */
public final class FlightMotion {
    /** Skyburst's coil tightens over this long (its arms gather over the same). */
    public static final float COILED = 17;
    /** A burst or dive braces over this long. */
    public static final float BRACED = 3;
    /** A barrel roll tucks and opens again over this many ticks ({@code FlightSkillService}'s roll). */
    public static final float ROLL = 12;
    /** A clap: the arms meet here. */
    public static final float CLAPPED = 8;
    /** A heavy landing: down by here, rising by here, up by here. */
    public static final float LANDED = 1, RISING = 4, RISEN = 10;
    /** A call: the hand on the spot by here; the raised hand comes down as a Microburst slams (shown until then). */
    public static final float POINTED = 1.5F, CALLED = Microburst.SLAM - 2;
    /** Stratosphere's uppercut lands a tick after it is shown. */
    public static final float STRUCK = 1;
    /** Her awakening: crouched to spring until here (the awakening's charge, in ticks), then launched. */
    public static final int AWAKENED = 20;
    /** A cast sweeps out and back over this long. */
    public static final float CAST = 10;

    /** Curled tight round the gathering wind, chin tucked. */
    private static final Beats COIL = Beats
            .from(BodyPose.torso(8, 0, 0).head(4, 0))
            .to(COILED, BodyPose.torso(30, 0, 0).head(14, 0), Ease.SMOOTH);

    /** Streamlined: the chest leads and the head comes up to look along the flight. */
    private static final Beats BRACE = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(BRACED, BodyPose.torso(-6, 0, 0).head(-8, 0), Ease.SNAP);

    /** Opened wide with the arms, then curled in as the hands meet, and the chest gives with the blow. */
    private static final Beats CLAP = Beats
            .from(BodyPose.torso(-8, 0, 0).head(-6, 0))
            .to(CLAPPED, BodyPose.torso(14, 0, 0).head(6, 0), Ease.DRIVE)
            .to(CLAPPED + 5, BodyPose.torso(6, 0, 0).head(2, 0), Ease.SMOOTH);

    /** Down hard: the hips take it, one hand on the ground, the head dipping late; then up again. */
    private static final Beats LAND = Beats
            .from(BodyPose.torso(48, 18, 8).hips(0, .5).stand(3, -7, 3, 6).head(10, .4).aim(1, 0))
            .to(LANDED, BodyPose.torso(64, 22, 12).stand(3, -8, 3, 8).head(18, .5).aim(1, 0), Ease.DRIVE)
            .hold(RISING)
            .to(RISEN, BodyPose.torso(14, 8, 2).hips(0, -.4).stand(2, -5, 2, 4).head(0, .2).aim(1, 0), Ease.SMOOTH);

    /** Leaning back, opened toward the spot; then folding over the hand that brings the wind down. */
    private static final Beats CALL = Beats
            .from(BodyPose.torso(-10, 16, -4).hips(0, -.6).stand(1.5, -4, 1.5, 3).head(-4, .2).aim(1, 0))
            .hold(CALLED - 3)
            .to(CALLED, BodyPose.torso(18, 20, 4).hips(0, .8).stand(1.5, -5, 1.5, 4).head(6, .3).aim(1, 0), Ease.DRIVE);

    /** A breath in that lifts her onto her toes, arms swept wide and back. */
    private static final Beats GATHER = Beats
            .from(BodyPose.torso(-4, 0, 0).stand(1.5, -2.5, 1.5, 2.5))
            .to(6, BodyPose.torso(-15, 0, 0).lift(1).stand(1.5, -2.5, 1.5, 2.5).head(-10, .2), Ease.SMOOTH);

    /** Reaching up and lifting: chest up, onto the toes. */
    private static final Beats LIFT = Beats
            .from(BodyPose.torso(-4, 0, 0).stand(1.5, -3, 1.5, 3))
            .to(5, BodyPose.torso(-16, 0, 0).lift(1.4).stand(1.5, -3, 1.5, 3).head(-16, .3), Ease.SMOOTH);

    /** Curled under the foe, then everything uncurls up through the fist. */
    private static final Beats UPPERCUT = Beats
            .from(BodyPose.torso(28, 12, 4).head(4, .2).aim(1, 0))
            .to(STRUCK, BodyPose.torso(-18, 24, -4).head(-12, .3).aim(1, 0), Ease.DRIVE)
            .to(STRUCK + 9, BodyPose.torso(-6, 10, 0).head(-4, .2).aim(1, 0), Ease.SMOOTH);

    /** Crouched to spring, one hand on the ground, looking up at whoever is falling; then launched up off it. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(30, 6, 4).stand(2.5, -5, 2.5, 4).head(-12, .1).aim(1, 0))
            .to(AWAKENED - 6, BodyPose.torso(64, 10, 12).stand(3, -8, 3, 8).head(-26, .1).aim(1, 0), Ease.SMOOTH)
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-12, 0, 0).lift(3).stand(1, -2, 1, 2).head(-14, .2), Ease.SNAP)
            .to(AWAKENED + 8, BodyPose.torso(-4, 0, 0).head(-6, .2), Ease.SMOOTH);

    private FlightMotion() {}

    /** Her body for one of her gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case FLIGHT_COIL -> COIL.at(age).sway(Beats.wave(age, 4, .8 * Beats.between(age, 0, COILED)), 0, 0, 0, 0);
            case FLIGHT_BRACE -> BRACE.at(age);
            case FLIGHT_ROLL -> {
                // Tucked round the middle of the roll, open at both ends of it.
                float tuck = (float) Math.sin(Math.PI * Beats.between(age, 0, ROLL));
                yield BodyPose.torso(24 * tuck, 0, 0).head(10 * tuck, 0);
            }
            case FLIGHT_CLAP -> CLAP.at(age);
            case FLIGHT_CAST -> {
                // The casting shoulder swings through with the arm and back.
                float sweep = (float) Math.sin(Math.PI * Beats.between(age, 0, CAST));
                yield BodyPose.torso(6 * sweep, 22 * sweep, 5 * sweep).aim(1, 0);
            }
            case FLIGHT_LAND -> LAND.at(age);
            case FLIGHT_CALL -> CALL.at(age);
            case FLIGHT_GATHER -> GATHER.at(age).sway(Beats.wave(age, 9, 1.2) * Beats.settled(age, 6), 0, 0, 0, 0);
            case FLIGHT_LIFT -> LIFT.at(age).sway(Beats.wave(age, 16, 1.4) * Beats.settled(age, 5), 0, 0, 0, 0);
            case FLIGHT_UPPERCUT -> UPPERCUT.at(age);
            case FLIGHT_AWAKEN -> AWAKEN.at(age);
            default -> BodyPose.NONE;
        };
    }
}
