package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a flyer's body moves within its flight: a body held up by the air, led by the chest. {@code FlightPoseRenderer}
 * already lays the whole body along the flight path and banks it; these gestures bend it inside that, at the waist and
 * the neck only, because in the air the legs are the flight's. Her arms (and trailing legs) are in
 * {@code FlightPoses}, and the older ones in {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. How to design one is in the animation
 * skill.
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
    /** Over the top and round: {@link FlightGeometry#LOOP}. */
    public static final float FLIPPED = FlightGeometry.LOOP;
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

    /** A stall: thrown back off it, then sagging. */
    private static final Beats STALL = Beats.from(BodyPose.torso(-4, 0, 0)).to(3, BodyPose.torso(-26, 8, -8).head(-14, .2), Ease.SNAP)
            .to(20, BodyPose.torso(16, -6, 10).head(20, 0), Ease.SMOOTH);
    /** Off the end of a run: the last step pushes, and the chest goes after it. */
    private static final Beats LAUNCH = Beats.from(BodyPose.torso(26, 14, 6).stand(1.5, -5, 1.5, 6).aim(1, 0)).to(3, BodyPose.torso(-14, 6, 0).lift(2).stand(1, -3, 1, 4).head(-10, .2).aim(1, 0), Ease.SNAP)
            .to(12, BodyPose.torso(-4, 0, 0).head(-6, 0), Ease.SMOOTH);
    /** The whole body goes into one beat of the arms, and comes up off it. */
    private static final Beats BEAT = Beats.from(BodyPose.torso(-10, 0, 0).head(-10, 0)).to(3, BodyPose.torso(24, 0, 0).head(-8, 0), Ease.DRIVE).to(8, BodyPose.torso(-8, 0, 0).head(-4, 0), Ease.SMOOTH)
            .to(12, BodyPose.torso(0, 0, 0), Ease.SMOOTH);
    /** Out of it, chest first, as hard as they went in. */
    private static final Beats PULL = Beats.from(BodyPose.torso(12, 0, 0)).to(3, BodyPose.torso(-28, 6, 0).head(-18, .1), Ease.SNAP).to(8, BodyPose.torso(-20, 4, 0).head(-12, .1), Ease.SMOOTH)
            .to(14, BodyPose.torso(-4, 0, 0), Ease.SMOOTH);
    /** They stop, leaning back against it with one shoulder. */
    private static final Beats BRAKE = Beats.from(BodyPose.torso(20, 0, 0)).to(2.5F, BodyPose.torso(-24, 14, 0).hips(0, 1.4).head(12, .3).aim(1, 0), Ease.SNAP).to(9, BodyPose.torso(-18, 12, 0).hips(0, 1).head(8, .3).aim(1, 0), Ease.SMOOTH)
            .to(14, BodyPose.NONE, Ease.SMOOTH);
    /** Everything they had has gone into the floor. Down on one knee over it, and up in their own time. */
    private static final Beats SPEND = Beats.from(BodyPose.torso(56, 20, 10).hips(0, .5).stand(3, -7, 3, 7).head(12, .4).aim(1, 0)).to(1.5F, BodyPose.torso(72, 26, 14).stand(3, -8, 3, 9).head(22, .5).aim(1, 0), Ease.DRIVE)
            .to(7, BodyPose.torso(62, 24, 12).stand(3, -8, 3, 8).head(-6, .4).aim(1, 0), Ease.SMOOTH).to(14, BodyPose.torso(10, 6, 0).stand(1.5, -4, 1.5, 3).head(0, .2).aim(1, 0), Ease.SMOOTH);
    /** Flat along the ground, one side of them nearly on it. */
    private static final Beats SKIM = Beats.from(BodyPose.torso(30, 10, 0)).to(2, BodyPose.torso(58, 34, 26).hips(1.4, -1).stand(3, -8, 4, 9).head(-34, .3).aim(1, 0), Ease.SNAP)
            .to(8, BodyPose.torso(54, 30, 24).hips(1.2, -1).stand(3, -8, 4, 8).head(-30, .3).aim(1, 0), Ease.SMOOTH).to(14, BodyPose.NONE, Ease.SMOOTH);
    /** One shoulder dropped into it, and the hips follow. */
    private static final Beats TURN = Beats.from(BodyPose.torso(0, -14, -6)).to(4, BodyPose.torso(8, 40, 24).hips(-1, .6).head(-4, -.3).aim(1, 0), Ease.DRIVE).to(10, BodyPose.torso(0, 8, 4).aim(1, 0), Ease.SMOOTH);

    // ---- Talon. Up on one leg, over the top of them, and every blow pushes off.
    private static final Beats HEEL = Beats.from(BodyPose.torso(-16, -10, 0).lift(1.5).stand(.5, -2, .5, 2).head(6, .3)).to(1.5F, BodyPose.torso(22, 14, 6).lift(3).head(14, .4), Ease.DRIVE)
            .to(5, BodyPose.torso(8, 6, 2).lift(2.4).head(8, .3), Ease.SMOOTH).to(10, BodyPose.NONE, Ease.SMOOTH);
    private static final Beats RAKE = Beats.from(BodyPose.torso(4, 46, 10).lift(2).head(0, -.3)).to(1.5F, BodyPose.torso(10, -48, -18).lift(3).head(4, .4), Ease.DRIVE)
            .to(5, BodyPose.torso(4, -30, -8).lift(2).head(2, .3), Ease.SMOOTH).to(11, BodyPose.NONE, Ease.SMOOTH);
    /** Folded at the top of it, and then both feet. */
    private static final Beats STOOP = Beats.from(BodyPose.torso(10, 0, 0)).to(3.5F, BodyPose.torso(42, 0, 0).lift(3).head(10, 0), Ease.SNAP).to(6, BodyPose.torso(-22, 0, 0).lift(1).stand(1.4, 3, 1.4, 3).head(30, 0), Ease.DRIVE)
            .to(9, BodyPose.torso(28, 0, 0).stand(2, -4, 2, 3).head(4, 0), Ease.SNAP).to(16, BodyPose.NONE, Ease.SMOOTH);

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
            case FLIGHT_LIFT -> LIFT.at(age).sway(Beats.wave(age, 16, 1.4) * Beats.settled(age, 5), 0, 0, 0, 0);
            case FLIGHT_UPPERCUT -> UPPERCUT.at(age);
            case FLIGHT_AWAKEN -> AWAKEN.at(age);
            case FLIGHT_STALL -> STALL.at(age).sway(Beats.wave(age, 7, 3), Beats.wave(age, 11, 4), 0, 0, 0);
            // Nothing in it at all: it goes the way the air pushes it.
            case FLIGHT_OUT -> BodyPose.torso(-14, 0, 6).head(-26, 0).sway(Beats.wave(age, 26, 3), Beats.wave(age, 40, 6), Beats.wave(age, 33, 4), 0, 0);
            case FLIGHT_CLIMB -> BodyPose.torso(-6 * Beats.move(age, 0, 5, Ease.SNAP), 14, 0).head(-22, .3).aim(1, 0).sway(Beats.wave(age, 20, .8), 0, 0, 0, 0);
            case FLIGHT_FOLD -> BodyPose.torso(-2, 0, 0).head(22 * Beats.move(age, 0, 4, Ease.SNAP), 0);
            // Standing on nothing, one hip out, as if there were a floor.
            case FLIGHT_HANG -> BodyPose.torso(2, 6, 0).hips(.7, 0).head(10, .1).sway(Beats.wave(age, 60, 1), 0, Beats.wave(age, 90, .8), Beats.wave(age, 80, .25), 0);
            case FLIGHT_LAUNCH -> LAUNCH.at(age);
            case FLIGHT_BEAT -> BEAT.at(age);
            case FLIGHT_PULL -> PULL.at(age);
            case FLIGHT_BRAKE -> BRAKE.at(age);
            case FLIGHT_SPEND -> SPEND.at(age);
            case FLIGHT_SKIM -> SKIM.at(age);
            case FLIGHT_FLIP -> {
                // Tight at the top, open at both ends.
                float tuck = (float) Math.sin(Math.PI * Beats.between(age, 0, FLIPPED));
                yield BodyPose.torso(38 * tuck, 0, 0).head(18 * tuck, 0);
            }
            case FLIGHT_TURN -> TURN.at(age);
            case FLIGHT_HEEL -> HEEL.at(age);
            case FLIGHT_RAKE -> RAKE.at(age);
            case FLIGHT_STOOP -> STOOP.at(age);
            default -> BodyPose.NONE;
        };
    }
}
