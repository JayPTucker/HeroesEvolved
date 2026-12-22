package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How Aurora's body moves: the planet's field is there like a strong wind, and everything is done by leaning on it. Five
 * families. <b>The haul</b> (pull, reel, fling, cast, swing, aim): drawn out toward the iron until it tears loose, then
 * sat back hard and hauled in from the hips. <b>The lean</b> (push, field, dome, anchor, hover): weight carried past the
 * feet, held up by the field itself. <b>The whip</b> (whip, back cut, crack, throw, spin): the hips turn first and the
 * light follows round. <b>The sky</b> (call, storm, gather, slam, awakening): arched up under the lights, then brought
 * down with them. <b>Lodestone</b> (jab, cross, kick, knee, sweep, backflip, slides). Arms: {@code client/AuroraPoses}.
 */
public final class AuroraMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.5F;
    /** Pull: reached out by here, stretched to it while the aurora is taut, torn loose, home. */
    public static final float REACHED = 3, TAUT = AuroraGeometry.PULL_TAUT, TORN = AuroraGeometry.PULL_TEAR + 1, HAULED = 17;
    /** The whip: wound by here, gone from the hand by here, through by here. */
    public static final float WOUND = 1, OUT = AuroraGeometry.WHIP_OUT, THROUGH = AuroraGeometry.WHIP_LANDS;
    /** The slam: up on the toes, then down with it. */
    public static final float RAISED = 2, SLAMMED = 4.5F;
    /** The awakening's charge: things begin to tremble toward her until here, then the field is hers. */
    public static final int AWAKENED = 30;

    // The haul.

    private static final Beats PULL = Beats
            .from(BodyPose.torso(8, 16, 3).hips(0, .8).stand(1, -5.5, 1, 4.5).aim(1, 0))
            .to(REACHED, BodyPose.torso(15, 22, 4).hips(0, 1.6).stand(1, -7, 1, 5.5).aim(1, 0), Ease.SNAP)
            .to(TAUT, BodyPose.torso(20, 24, 5).hips(0, 2).stand(1, -7.5, 1, 6).head(-6, .1).aim(1, 0), Ease.SMOOTH)
            .to(TORN, BodyPose.torso(-16, -20, -4).hips(0, -1.8).stand(1.6, -7, 1.6, 4.5).head(-4, .2).aim(1, 0), Ease.SNAP)
            .to(HAULED, BodyPose.torso(-6, -8, 0).hips(0, -.6).stand(1.5, -5, 1.5, 4), Ease.SMOOTH);

    /** Hand over hand on something that pulls back: low, sat right back against it. */
    private static final Beats REEL = Beats
            .from(BodyPose.torso(12, 14, 3).hips(0, 1).stand(1.5, -6.5, 1.5, 5).aim(1, 1))
            .to(5, BodyPose.torso(-14, 12, 0).hips(0, -1.8).stand(2, -7, 2, 4.5).head(4, .1).aim(1, 1), Ease.SNAP);

    private static final Beats FLING = Beats
            .from(BodyPose.torso(-8, -32, -6).hips(0, -.8).stand(1, -5, 1, 4).aim(1, 0))
            .to(ARRIVED, BodyPose.torso(18, 32, 7).hips(.3, 1.6).stand(1, -6.5, 1, 5).head(-2, .1).aim(1, 0), Ease.DRIVE)
            .to(10, BodyPose.torso(8, 14, 2).stand(1, -5, 1, 4).aim(1, 0), Ease.SMOOTH);

    /** A ribbon laid or a rail thrown out: a long underarm from the hips, one line from back foot to fingertips. */
    private static final Beats CAST = Beats
            .from(BodyPose.torso(16, -18, -8).hips(0, -.4).stand(1.5, -5, 1.5, 5).aim(1, 0))
            .to(3, BodyPose.torso(10, 30, 6).hips(0, 1.6).stand(.6, -7.5, .6, 6).head(-4, .1).aim(1, 0), Ease.SNAP)
            .hold(9)
            .to(16, BodyPose.torso(4, 12, 2).stand(1, -5, 1, 4).aim(1, 0), Ease.SMOOTH);

    /** Hanging off a ribbon of light: the body streams from the hand. */
    private static final Beats SWING = Beats
            .from(BodyPose.torso(-8, 12, 4).head(-10, .2).aim(1, 0))
            .to(5, BodyPose.torso(-18, 16, 8).head(-14, .2).aim(1, 0), Ease.SMOOTH);

    /** The slug held between both hands, sinking lower as the hoops spin up; let go it is a push. */
    private static final Beats AIM = Beats
            .from(BodyPose.torso(8, 20, 0).stand(1.5, -5, 1.5, 4).aim(1, 1))
            .to(6, BodyPose.torso(10, 28, 2).hips(0, -.6).stand(2, -7, 2, 6).head(4, .1).aim(1, 1), Ease.SMOOTH)
            .to(AuroraGeometry.DRIVER_CHARGE, BodyPose.torso(14, 34, 3).hips(0, -1.4).stand(2.6, -8, 2.6, 7).head(6, .1).aim(1, 1), Ease.SMOOTH);

    // The lean.

    private static final Beats PUSH = Beats
            .from(BodyPose.torso(10, 0, 0).hips(0, 1.8).stand(.8, -5.5, .8, 4.5).head(-8, 0).aim(1, 1))
            .hold(ARRIVED)
            .to(5, BodyPose.torso(20, 0, 0).hips(0, 2.2).stand(1, -7, 1, 6).head(-14, 0).aim(1, 1), Ease.SNAP)
            .to(12, BodyPose.torso(4, 0, 0).stand(1, -4.5, 1, 3.5).aim(1, 1), Ease.SMOOTH);

    /** One palm laid on the field, the shoulder behind it: leaning on a wind that holds. */
    private static final Beats FIELD = Beats
            .from(BodyPose.torso(8, 18, 3).hips(0, 1).stand(1, -5.5, 1, 4.5).aim(1, 0))
            .to(4, BodyPose.torso(17, 26, 6).hips(.2, 1.8).stand(1.4, -7, 1.4, 6).head(-8, .1).aim(1, 0), Ease.SMOOTH);

    /** Both arms out against the inside of the dome, chest up: held open. */
    private static final Beats DOME = Beats
            .from(BodyPose.torso(14, 0, 0).stand(2, -3, 2, 3).head(8, .2))
            .to(AuroraGeometry.DOME_RISE, BodyPose.torso(-8, 0, 0).hips(0, -.4).stand(3.6, -3, 3.6, 3).head(-8, .1), Ease.SNAP);

    private static final Beats ANCHOR = Beats
            .from(BodyPose.torso(-6, 0, 0).stand(2, -3, 2, 3))
            .to(2.5F, BodyPose.torso(20, 0, 0).hips(0, -.4).stand(6, 2, 6, -2).head(4, .2), Ease.DRIVE)
            .to(14, BodyPose.torso(10, 0, 0).stand(5, 1.5, 5, -1.5).head(2, .2), Ease.SMOOTH);

    /** Lying a little forward on it, the way one leans into a gale. In the air the legs are the wind's. */
    private static final Beats HOVER = Beats
            .from(BodyPose.torso(2, 0, 0).head(-2, .1))
            .to(6, BodyPose.torso(12, 0, 0).head(-10, .1), Ease.SMOOTH);

    private static final Beats LEAP = Beats
            .from(BodyPose.torso(22, 0, 0).head(-12, .1))
            .to(3, BodyPose.torso(-18, 0, 0).head(-14, .2), Ease.SNAP)
            .to(13, BodyPose.torso(-4, 0, 0).head(-4, .1), Ease.SMOOTH);

    // The whip.

    private static final Beats WHIP = Beats
            .from(BodyPose.torso(-6, -26, -6).hips(-.3, -.6).stand(1.4, -4.5, 1.4, 4).aim(1, 0))
            .hold(WOUND)
            .to(OUT, BodyPose.torso(14, 34, 8).hips(.4, 1.6).stand(1, -7, 1, 5.5).head(-2, .1).aim(1, 0), Ease.DRIVE)
            .to(THROUGH, BodyPose.torso(8, 26, 4).hips(.2, .4).stand(1, -6, 1, 5).aim(1, 0), Ease.SMOOTH)
            .to(15, BodyPose.torso(-4, 6, 0).hips(0, -.4).stand(1.2, -4.5, 1.2, 3.5).aim(1, 0), Ease.SMOOTH);

    /** The back cut: unwound the other way, from the far hip. */
    private static final Beats WHIP_BACK = Beats
            .from(BodyPose.torso(10, 34, 8).hips(.4, .4).stand(1, -6, 1, 5).aim(1, 0))
            .to(OUT, BodyPose.torso(8, -26, -8).hips(-.5, 1).stand(1.6, -5, 1.6, 5).head(-2, .1).aim(1, 0), Ease.DRIVE)
            .to(12, BodyPose.torso(2, -8, 0).stand(1.2, -4.5, 1.2, 3.5), Ease.SMOOTH);

    /** Overhead and down, the crack at the end of it. */
    private static final Beats CRACK = Beats
            .from(BodyPose.torso(-20, -10, -4).hips(0, -.8).stand(1.5, -4, 1.5, 4).head(-10, .2))
            .to(OUT, BodyPose.torso(34, 14, 4).hips(0, 1.6).stand(1.4, -7.5, 1.4, 6).head(-8, .1), Ease.DRIVE)
            .to(12, BodyPose.torso(8, 4, 0).stand(1.2, -5, 1.2, 4), Ease.SMOOTH);

    private static final Beats THROW = Beats
            .from(BodyPose.torso(-4, -30, -5).hips(-.2, -.6).stand(1, -5, 1, 4).aim(1, 0))
            .hold(1)
            .to(AuroraGeometry.VOLLEY_THROW, BodyPose.torso(12, 30, 6).hips(.3, 1.2).stand(1, -6.5, 1, 5).aim(1, 0), Ease.DRIVE)
            .to(12, BodyPose.torso(4, 10, 0).stand(1, -4.5, 1, 3.5).aim(1, 0), Ease.SMOOTH);

    private static final BodyPose SPIN = BodyPose.torso(6, 6, 0).stand(2.4, -4, 2.4, 3.5).head(2, .1);
    private static final BodyPose GUARD = BodyPose.torso(14, 14, 4).hips(0, .6).stand(1.6, -6.5, 1.6, 5.5).head(6, .1).aim(1, 0);

    // The sky.

    private static final Beats CALL = Beats
            .from(BodyPose.torso(18, -8, 0).stand(2, -3, 2, 3).head(16, .3))
            .to(5, BodyPose.torso(-18, 6, 3).hips(0, -.6).stand(2.4, -4, 2.4, 3.5).head(-20, .2), Ease.SNAP);

    private static final Beats STORM = Beats
            .from(BodyPose.torso(26, 0, 0).stand(3, -3, 3, 3).head(18, .4))
            .to(4, BodyPose.torso(30, 0, 0).hips(0, -.4).stand(3.4, -3, 3.4, 3).head(20, .4), Ease.SMOOTH)
            .to(7, BodyPose.torso(-20, 0, 0).lift(1.2).stand(3, -3, 3, 3).head(-16, 0), Ease.SNAP)
            .to(22, BodyPose.torso(-8, 0, 0).stand(3, -3, 3, 3).head(-8, 0), Ease.SMOOTH);

    /** Let go in every direction from the middle. */
    private static final Beats RING = Beats
            .from(BodyPose.torso(20, -10, -3).stand(3, -3, 3, 3).head(14, .4))
            .to(AuroraGeometry.REPULSE_FIRES, BodyPose.torso(-14, 4, 0).hips(0, .4).stand(3.4, -3, 3.4, 3).head(-12, 0), Ease.SNAP)
            .to(13, BodyPose.torso(-2, 0, 0).stand(2.4, -3, 2.4, 3), Ease.SMOOTH);

    /** Drawn in tight round the middle, sinking as it builds. */
    private static final Beats GATHER = Beats
            .from(BodyPose.torso(10, -6, -2).stand(2.4, -3, 2.4, 3).head(8, .4))
            .to(8, BodyPose.torso(20, -10, -4).stand(3.4, -3, 3.4, 3).head(14, .4), Ease.SMOOTH)
            .to(AuroraGeometry.REPULSE_FULL, BodyPose.torso(27, -14, -5).hips(0, -.4).stand(4.6, -3, 4.6, 3).head(18, .5), Ease.SMOOTH);

    private static final Beats SLAM = Beats
            .from(BodyPose.torso(-16, 0, 0).lift(1).stand(2, -3.5, 2, 3.5).head(-12, .2))
            .hold(RAISED)
            .to(SLAMMED, BodyPose.torso(38, 8, 2).hips(0, 1).stand(2.4, -7.5, 2.4, 7).head(4, .3), Ease.DRIVE)
            .to(9, BodyPose.torso(34, 8, 2).hips(0, .8).stand(2.4, -7, 2.4, 6.5).head(-12, .2), Ease.SMOOTH)
            .to(16, BodyPose.torso(8, 0, 0).stand(2, -4.5, 2, 4.5), Ease.SMOOTH);

    /** It takes hold of her before she takes hold of it: folded round the hum in her chest, then up under the first lights. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.5, -3, 1.5, 3).head(6, .3))
            .to(12, BodyPose.torso(24, -10, -5).stand(3, -3, 3, 3).head(20, .5), Ease.SMOOTH)
            .to(AWAKENED - 2, BodyPose.torso(30, -12, -6).hips(0, -.4).stand(3.8, -3, 3.8, 3).head(22, .5), Ease.SMOOTH)
            .to(AWAKENED + 2, BodyPose.torso(-22, 0, 0).lift(1.4).stand(2.6, -3, 2.6, 3).head(-20, 0), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(-14, 0, 0).stand(3, -3.4, 3, 3.4).head(-14, 0), Ease.SMOOTH)
            .to(AWAKENED + 30, BodyPose.torso(-6, 0, 0).stand(2.4, -3, 2.4, 3).head(-6, 0), Ease.SMOOTH);

    // Lodestone.

    private static final Beats JAB = Beats
            .from(BodyPose.torso(11, -26, -4).hips(0, 1).stand(1, 5, 0, -6).aim(0, 1))
            .hold(ARRIVED)
            .to(5, BodyPose.torso(2, -10, -2).hips(0, -.6).stand(1, 4.5, 1, -5).aim(0, 1), Ease.SNAP);
    private static final Beats CROSS = Beats
            .from(BodyPose.torso(13, 34, 6).hips(0, 1.3).stand(0, -5.5, 1, 6).aim(1, 0))
            .hold(ARRIVED)
            .to(5, BodyPose.torso(0, 14, 2).hips(0, -.8).stand(1, -6, 1, 4.5).aim(1, 0), Ease.SNAP);
    private static final Beats KICK = Beats
            .from(BodyPose.torso(4, -14, 0).head(0, .1))
            .to(2, BodyPose.torso(-6, 0, 4).head(2, .1), Ease.SMOOTH)
            .to(3.5F, BodyPose.torso(-20, -12, 14).hips(0, -.3).head(-8, .3), Ease.SNAP)
            .hold(7)
            .to(12, BodyPose.torso(6, -8, 0).head(-2, .2), Ease.SMOOTH);
    /** A knee driven through at the end of a run, the arms hauled down past it. */
    private static final Beats KNEE = Beats
            .from(BodyPose.torso(-10, 8, 0).head(-4, .1))
            .to(2, BodyPose.torso(16, -10, 0).hips(0, 2).lift(1).head(4, .2), Ease.DRIVE)
            .hold(6)
            .to(14, BodyPose.torso(6, 0, 0), Ease.SMOOTH);
    private static final Beats SWEEP = Beats
            .from(BodyPose.torso(6, -14, 0))
            .to(2, BodyPose.torso(36, 0, 0).hips(0, -.4).head(-24, .1), Ease.SNAP)
            .hold(9)
            .to(13, BodyPose.torso(6, -10, 0).head(-2, .2), Ease.SMOOTH);
    private static final Beats BACKFLIP = Beats
            .from(BodyPose.torso(4, -10, 0))
            .to(2, BodyPose.torso(-20, 0, 0).hips(0, .3).head(-14, 0), Ease.SMOOTH)
            .to(5, BodyPose.torso(30, 0, 0).head(12, 0), Ease.SNAP)
            .hold(10)
            .to(13, BodyPose.torso(10, -6, 0).hips(0, -.3).head(-4, .2), Ease.SMOOTH);
    /** Down on the ground's field, one leg out, a hand trailing on it. */
    private static final Beats SLIDE = Beats
            .from(BodyPose.torso(8, 0, 0).head(-4, .1))
            .to(ARRIVED, BodyPose.torso(30, 24, 8).stand(3.4, -8, 3.4, 5).head(-22, .1), Ease.SNAP)
            .hold(8)
            .to(12, BodyPose.torso(8, 6, 0).stand(1.5, -4, 1.5, 3).head(-4, .1), Ease.SMOOTH);
    private static final Beats SLIDE_SIDE = Beats
            .from(BodyPose.torso(8, 0, 4).head(-2, .1))
            .to(ARRIVED, BodyPose.torso(22, 6, 16).hips(1.4, 0).stand(6.4, -2, 2.4, 2).head(-12, .1), Ease.SNAP)
            .hold(7)
            .to(12, BodyPose.torso(6, 0, 2).stand(2, -3, 2, 3), Ease.SMOOTH);

    private AuroraMotion() {}

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case AURORA_PULL -> PULL.at(age);
            // Hand over hand: each haul rocks the weight back again.
            case AURORA_REEL -> REEL.at(age).sway(Beats.wave(age, 14, 4) * Beats.settled(age, 5), Beats.wave(age, 28, 6) * Beats.settled(age, 5), 0, 0, 0);
            case AURORA_FLING -> FLING.at(age);
            case AURORA_CAST -> CAST.at(age);
            case AURORA_SWING -> SWING.at(age).sway(Beats.wave(age, 34, 5) * Beats.settled(age, 5), 0, Beats.wave(age, 48, 3) * Beats.settled(age, 5), 0, 0);
            case AURORA_AIM -> AIM.at(age).sway(Beats.wave(age, 2.6F, .5 * Beats.between(age, 6, AuroraGeometry.DRIVER_CHARGE)), 0, 0, 0, 0);
            case AURORA_PUSH -> PUSH.at(age);
            case AURORA_FIELD -> FIELD.at(age).sway(Beats.wave(age, 20, 2) * Beats.settled(age, 4), 0, Beats.wave(age, 31, 1.4) * Beats.settled(age, 4), 0, 0);
            case AURORA_DOME -> DOME.at(age).sway(Beats.wave(age, 28, 1.6) * Beats.settled(age, 6), Beats.wave(age, 60, 3) * Beats.settled(age, 6), 0, 0, 0);
            case AURORA_ANCHOR -> ANCHOR.at(age);
            case AURORA_HOVER -> HOVER.at(age).sway(Beats.wave(age, 40, 2) * Beats.settled(age, 6), 0, Beats.wave(age, 54, 2.4) * Beats.settled(age, 6), 0, 0);
            case AURORA_LEAP -> LEAP.at(age);
            case AURORA_WHIP -> WHIP.at(age);
            case AURORA_WHIP_BACK -> WHIP_BACK.at(age);
            case AURORA_CRACK -> CRACK.at(age);
            case AURORA_THROW -> THROW.at(age);
            // The ring turns round her and she rides its turn.
            case AURORA_SPIN -> SPIN.sway(Beats.wave(age, 20, 2), Beats.wave(age, 20, 9), Beats.wave(age + 5, 20, 4), Beats.wave(age, 20, .5), 0);
            case AURORA_GUARD -> GUARD.sway(Beats.wave(age, 22, 1.4), 0, 0, 0, 0);
            case AURORA_CALL -> CALL.at(age).sway(Beats.wave(age, 26, 1.8) * Beats.settled(age, 5), 0, Beats.wave(age, 40, 2) * Beats.settled(age, 5), 0, 0);
            case AURORA_STORM -> STORM.at(age);
            case AURORA_RING -> RING.at(age);
            case AURORA_GATHER -> GATHER.at(age).sway(Beats.wave(age, 2.8F, .8 * Beats.between(age, 4, AuroraGeometry.REPULSE_FULL)), 0, 0, 0, 0);
            case AURORA_SLAM -> SLAM.at(age);
            case AURORA_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3, .3 + 1.8 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0, 0, 0);
            case AURORA_JAB -> JAB.at(age);
            case AURORA_CROSS -> CROSS.at(age);
            case AURORA_KICK -> KICK.at(age);
            case AURORA_KNEE -> KNEE.at(age);
            case AURORA_SWEEP -> SWEEP.at(age);
            case AURORA_BACKFLIP -> BACKFLIP.at(age);
            case AURORA_SLIDE -> SLIDE.at(age);
            case AURORA_SLIDE_RIGHT -> SLIDE_SIDE.at(age);
            case AURORA_SLIDE_LEFT -> SLIDE_SIDE.at(age).mirrored();
            default -> BodyPose.NONE;
        };
    }
}
