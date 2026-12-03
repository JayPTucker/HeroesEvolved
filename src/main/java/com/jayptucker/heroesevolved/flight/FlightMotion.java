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
            default -> BodyPose.NONE;
        };
    }
}
