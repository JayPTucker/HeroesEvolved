package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How Sunborn's body moves: a gunslinger who never hurries. The weight sits on one hip, the hand is the only fast thing,
 * and the shot's kick runs back through a loose body that lets it. Four families. <b>The draw</b> (draw, fan, aim, gather,
 * blast, holster): from the hip, side on, knocked back and rolled with. <b>The held light</b> (beam, sweep, slash, prism,
 * steer, shield, drink): the arm locked and the body quiet behind it, turning like a turret. <b>The flash</b> (flash,
 * cover, throw, step, crescent): shut tight, then flung open. <b>The sun</b> (call, array, zenith, give, hover, the
 * awakening): chest up and open, as if to warmth. Arms: {@code client/SunbornPoses}.
 */
public final class SunbornMotion {
    /** A shot from the hip: levelled by here, kicked up by here, settled by here. */
    public static final float DRAWN = 1.2F, KICKED = 3, SETTLED = 8;
    /** A sweep of the beam: wound by here, across by here. */
    public static final float WOUND = 1, ACROSS = SunbornGeometry.CUT_TICKS;
    /** The flash: shut by here, thrown open by here. */
    public static final float SHUT = 2, OPENED = SunbornGeometry.FLASH_AT;
    /** The hand that calls the sun: up by here, pointed down by here. */
    public static final float RAISED = 4, CALLED = SunbornGeometry.FOCUS - 2;
    /** The awakening's charge: light climbs the veins until here, then it is noon. */
    public static final int AWAKENED = 30;

    // The draw.

    private static final Beats DRAW = Beats
            .from(BodyPose.torso(2, 30, 5).hips(.9, .2).stand(.6, -5, 1.2, 4).head(2, 0).aim(1, 0))
            .hold(DRAWN)
            .to(KICKED, BodyPose.torso(-9, 20, 1).hips(.6, -1).stand(.6, -5, 1.2, 4).head(-2, .1).aim(1, 0), Ease.SNAP)
            .to(SETTLED, BodyPose.torso(-2, 24, 4).hips(.9, 0).stand(.6, -5, 1.2, 4).aim(1, 0), Ease.SMOOTH);

    /** Square to them, the off hand working over the main: six kicks run together. */
    private static final Beats FAN = Beats
            .from(BodyPose.torso(8, 18, 2).hips(.4, .4).stand(1.6, -5.5, 1.6, 4.5).head(4, .1).aim(1, 0))
            .to(4, BodyPose.torso(-10, 10, 0).hips(0, -1.2).stand(2, -6, 2, 4).head(-4, .1).aim(1, 0), Ease.SNAP)
            .to(12, BodyPose.torso(-2, 12, 0).stand(1.4, -5, 1.4, 4).aim(1, 0), Ease.SMOOTH);

    /** Both guns shaken out at the sides, the weight dropped onto one hip. */
    private static final Beats HOLSTER = Beats
            .from(BodyPose.torso(2, 6, 0).stand(1, -3, 1, 2.5))
            .to(5, BodyPose.torso(10, -6, 5).hips(1.2, 0).stand(.6, -2, 2, 2).head(12, .3), Ease.SMOOTH)
            .hold(16)
            .to(22, BodyPose.torso(2, 12, 2).hips(.4, 0).stand(.8, -4, 1.2, 3), Ease.SNAP);

    /** Side on and still, cheek to the shoulder. */
    private static final Beats AIM = Beats
            .from(BodyPose.torso(2, 30, 3).hips(.6, 0).stand(.6, -5, 1, 4).aim(1, 1))
            .to(SunbornGeometry.AIM_FULL, BodyPose.torso(4, 44, 4).hips(.5, -.4).stand(1, -7, 1.4, 5.5).head(4, 0).aim(1, 1), Ease.SMOOTH);

    /** The lens held before the palm, drawn back toward the chest as it fills. */
    private static final Beats GATHER = Beats
            .from(BodyPose.torso(4, 16, 2).stand(1, -4.5, 1, 3.5).aim(1, 1))
            .to(SunbornGeometry.HEAVY_FULL, BodyPose.torso(-10, -12, -3).hips(0, -1.4).stand(1.8, -6.5, 1.8, 4).head(4, .1).aim(1, 1), Ease.SMOOTH);

    private static final Beats BLAST = Beats
            .from(BodyPose.torso(12, 8, 0).hips(0, 1.6).stand(1, -6, 1, 5).head(-6, 0).aim(1, 1))
            .hold(DRAWN)
            .to(4, BodyPose.torso(-16, 4, 0).hips(0, -1.8).stand(1.6, -7.5, 1.6, 4).head(-4, .1).aim(1, 1), Ease.SNAP)
            .to(13, BodyPose.torso(-2, 4, 0).stand(1.2, -5, 1.2, 4).aim(1, 1), Ease.SMOOTH);

    private static final Beats BLAST_HOLD = Beats
            .from(BodyPose.torso(10, 6, 0).hips(0, 1).stand(1.4, -6.5, 1.4, 5.5).aim(1, 1))
            .to(5, BodyPose.torso(20, 6, 0).hips(0, 1.2).stand(1.8, -8, 1.8, 7).head(-6, .1).aim(1, 1), Ease.SMOOTH);

    // The held light.

    private static final Beats BEAM = Beats
            .from(BodyPose.torso(2, 26, 3).hips(.4, .4).stand(.8, -5.5, 1, 4.5).aim(1, 0))
            .to(SunbornGeometry.GLASS_FORMS + 2, BodyPose.torso(8, 34, 5).hips(.4, .8).stand(1.2, -7, 1.4, 6).head(0, 0).aim(1, 0), Ease.SMOOTH);

    private static final Beats SWEEP = Beats
            .from(BodyPose.torso(2, -34, -4).hips(-.4, -.2).stand(1.8, -4, 1.8, 4))
            .hold(WOUND)
            .to(ACROSS, BodyPose.torso(8, 38, 6).hips(.6, .6).stand(1.8, -5.5, 1.8, 5).head(0, .1), Ease.DRIVE)
            .to(13, BodyPose.torso(2, 16, 2).stand(1.4, -4.5, 1.4, 3.5), Ease.SMOOTH);

    private static final Beats PRISM = Beats
            .from(BodyPose.torso(-4, -14, -2).stand(1.2, -4, 1.2, 3))
            .to(SunbornGeometry.PRISM_FORMS, BodyPose.torso(9, 22, 4).hips(0, 1.2).stand(1, -6, 1, 5).head(2, .1).aim(1, 0), Ease.SNAP)
            .to(14, BodyPose.torso(2, 12, 2).stand(1, -4.5, 1, 3.5).aim(1, 0), Ease.SMOOTH);

    private static final BodyPose PRISM_HELD = BodyPose.torso(4, 18, 3).hips(.4, 0).stand(1, -5, 1.2, 4).aim(1, 0);
    /** One hand drawing the spot along the ground out there, the body turning after it. */
    private static final BodyPose STEERING = BodyPose.torso(8, 20, 4).hips(.5, .4).stand(1.2, -5.5, 1.4, 4.5).head(6, .1).aim(1, 0);

    private static final Beats SHIELD = Beats
            .from(BodyPose.torso(20, 0, 0).stand(2, -3, 2, 3).head(12, .3))
            .to(4, BodyPose.torso(10, 26, 4).hips(0, .4).stand(2, -6, 2, 5).head(6, .1), Ease.SNAP);

    /** Head back, arms out low, everything open to it. */
    private static final Beats DRINK = Beats
            .from(BodyPose.torso(12, 0, 0).stand(2, -3, 2, 3).head(12, .3))
            .to(8, BodyPose.torso(-14, 0, 0).hips(0, -.4).stand(3, -3, 3, 3).head(-24, .1), Ease.SMOOTH)
            .to(SunbornGeometry.DRINK_MOST, BodyPose.torso(-24, 0, 0).hips(0, -.6).lift(1).stand(3, -3, 3, 3).head(-28, .1), Ease.SMOOTH);

    // The flash.

    private static final Beats FLASH = Beats
            .from(BodyPose.torso(16, -10, -3).stand(2, -3.5, 2, 3).head(16, .3))
            .hold(SHUT)
            .to(OPENED, BodyPose.torso(-14, 8, 2).hips(0, .4).stand(2.4, -4, 2.4, 3.5).head(-6, 0), Ease.SNAP)
            .to(12, BodyPose.torso(-2, 4, 0).stand(1.6, -3.5, 1.6, 3), Ease.SMOOTH);

    private static final Beats FLASH_HOLD = Beats
            .from(BodyPose.torso(16, -8, -3).stand(2.2, -3.5, 2.2, 3).head(16, .3))
            .to(SunbornGeometry.FLASH_FULL, BodyPose.torso(30, -14, -5).hips(0, -.4).stand(4, -4, 4, 3.5).head(22, .4), Ease.SMOOTH);

    /** Thrown back over the shoulder on the run, without looking. */
    private static final Beats COVER = Beats
            .from(BodyPose.torso(18, 10, 4).head(-10, .1))
            .to(2, BodyPose.torso(14, -36, -8).head(-8, .1), Ease.SNAP)
            .to(11, BodyPose.torso(8, 0, 0).head(-4, .1), Ease.SMOOTH);

    private static final Beats THROW = Beats
            .from(BodyPose.torso(-8, -30, -6).hips(-.2, -.6).stand(1, -5, 1, 4).aim(1, 0))
            .hold(.5F)
            .to(2, BodyPose.torso(16, 32, 6).hips(.3, 1.4).stand(1, -6.5, 1, 5).aim(1, 0), Ease.DRIVE)
            .to(12, BodyPose.torso(4, 12, 2).stand(1, -4.5, 1, 3.5).aim(1, 0), Ease.SMOOTH);

    /** The crescent's heel has swept from low across her to high and out by this tick, and its light with it. */
    public static final int CRESCENT_SWEPT = 4;
    /** The leg is back under her by this tick. */
    public static final int CRESCENT_DOWN = 13;
    private static final Beats CRESCENT = Beats
            .from(BodyPose.torso(6, 16, -8).head(2, .1))
            .to(1.5F, BodyPose.torso(-4, 6, -10).hips(-.4, 0).head(2, .1), Ease.SMOOTH)
            .to(CRESCENT_SWEPT, BodyPose.torso(-26, -26, -20).hips(-1, -.4).head(-4, .3), Ease.SNAP)
            .hold(7)
            .to(CRESCENT_DOWN, BodyPose.torso(2, 6, -2).hips(-.2, 0).head(0, .1), Ease.SMOOTH);

    /** Already there: arriving low and side on, straightening out of it. */
    private static final Beats STEP = Beats
            .from(BodyPose.torso(22, 26, 6).hips(.6, .8).stand(1.6, -7, 1.6, 5.5).head(-12, .1))
            .to(8, BodyPose.torso(2, 20, 3).hips(.8, 0).stand(.8, -4.5, 1.2, 3.5), Ease.SNAP);

    // The sun.

    private static final Beats CALL = Beats
            .from(BodyPose.torso(6, -8, 0).stand(1.4, -3, 1.4, 3).head(4, .2))
            .to(RAISED, BodyPose.torso(-16, 10, 3).hips(.4, -.6).stand(1.8, -4, 2, 3.5).head(-18, .2), Ease.SMOOTH)
            .hold(CALLED - 2)
            .to(CALLED + 1, BodyPose.torso(16, 22, 5).hips(.2, 1).stand(1.4, -6, 1.4, 5).head(4, .2), Ease.DRIVE);

    /** Both arms opened slowly along the ring of lenses as it closes. */
    private static final Beats ARRAY = Beats
            .from(BodyPose.torso(14, 0, 0).stand(2, -3, 2, 3).head(10, .3))
            .to(12, BodyPose.torso(-10, 0, 0).hips(0, -.4).stand(3, -3.5, 3, 3.5).head(-10, .1), Ease.SMOOTH)
            .to(SunbornGeometry.BURST_CLOSES, BodyPose.torso(-18, 0, 0).hips(0, -1).stand(3.6, -4.5, 3.6, 4).head(-6, .1), Ease.SMOOTH);

    private static final Beats ZENITH = Beats
            .from(BodyPose.torso(24, 0, 0).stand(2.6, -3, 2.6, 3).head(18, .4))
            .hold(3)
            .to(6, BodyPose.torso(-20, 0, 0).lift(1.4).stand(2.4, -3, 2.4, 3).head(-20, 0), Ease.SNAP)
            .to(23, BodyPose.torso(-6, 0, 0).stand(2, -3, 2, 3).head(-6, 0), Ease.SMOOTH);

    private static final Beats GIVE = Beats
            .from(BodyPose.torso(-4, -6, 0).stand(1.2, -3, 1.2, 3))
            .to(5, BodyPose.torso(14, 12, 2).hips(0, 1.4).stand(1.2, -5.5, 1.2, 4.5).head(8, .2).aim(1, 1), Ease.SMOOTH)
            .hold(13)
            .to(20, BodyPose.torso(2, 4, 0).stand(1, -3, 1, 3), Ease.SMOOTH);

    /** Standing on nothing, one knee easy. The legs are the air's. */
    private static final Beats HOVER = Beats
            .from(BodyPose.torso(-2, 6, 0))
            .to(6, BodyPose.torso(-6, 12, 2).head(4, .1), Ease.SMOOTH);

    /** The light finds the veins and climbs them: folded over glowing hands, then the chest opens and it is noon. */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.2, -2.5, 1.2, 2.5).head(10, .4))
            .to(12, BodyPose.torso(16, 0, 0).stand(2, -3, 2, 3).head(26, .5), Ease.SMOOTH)
            .to(AWAKENED - 2, BodyPose.torso(22, 0, 0).stand(2.6, -3, 2.6, 3).head(28, .5), Ease.SMOOTH)
            .to(AWAKENED + 2, BodyPose.torso(-24, 0, 0).lift(1.6).stand(2.4, -3, 2.4, 3).head(-24, 0), Ease.SNAP)
            .to(AWAKENED + 12, BodyPose.torso(-16, 0, 0).stand(2.6, -3, 2.6, 3).head(-16, 0), Ease.SMOOTH)
            .to(AWAKENED + 30, BodyPose.torso(-6, 6, 0).hips(.4, 0).stand(1.6, -3, 1.6, 3).head(-6, 0), Ease.SMOOTH);

    private SunbornMotion() {}

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case SUN_DRAW -> DRAW.at(age);
            case SUN_DRAW_OFF -> DRAW.at(age).mirrored();
            case SUN_FAN -> FAN.at(age).sway(-3 * Beats.jolt(age % 1.6F, 0, 1.6F) * (age < 9 ? 1 : 0), 0, 0, 0, 0);
            case SUN_HOLSTER -> HOLSTER.at(age);
            case SUN_AIM -> AIM.at(age).sway(Beats.wave(age, 36, .6) * Beats.settled(age, SunbornGeometry.AIM_FULL), 0, 0, 0, 0);
            case SUN_GATHER -> GATHER.at(age).sway(Beats.wave(age, 24, 1.2) * Beats.settled(age, SunbornGeometry.HEAVY_FULL), 0, 0, 0, 0);
            case SUN_BLAST -> BLAST.at(age);
            case SUN_BLAST_HOLD -> BLAST_HOLD.at(age).sway(Beats.wave(age, 3.4F, .7) * Beats.settled(age, 5), 0, 0, 0, 0);
            case SUN_BEAM -> BEAM.at(age).sway(Beats.wave(age, 28, 1.2) * Beats.settled(age, 6), 0, Beats.wave(age, 44, 1) * Beats.settled(age, 6), 0, 0);
            case SUN_SWEEP -> SWEEP.at(age);
            case SUN_SLASH -> SWEEP.at(age).mirrored();
            case SUN_PRISM -> PRISM.at(age);
            case SUN_PRISM_HOLD -> PRISM_HELD.sway(Beats.wave(age, 30, 1.2), Beats.wave(age, 52, 2), 0, 0, 0);
            case SUN_STEER -> STEERING.sway(Beats.wave(age, 26, 1.6), Beats.wave(age, 40, 5), Beats.wave(age, 40, 1.5), Beats.wave(age, 40, .4), 0);
            case SUN_SHIELD -> SHIELD.at(age).sway(Beats.wave(age, 26, 1.2) * Beats.settled(age, 4), 0, 0, 0, 0);
            case SUN_DRINK -> DRINK.at(age).sway(Beats.wave(age, 22, 2) * Beats.settled(age, 8), 0, 0, 0, 0);
            case SUN_FLASH -> FLASH.at(age);
            case SUN_FLASH_HOLD -> FLASH_HOLD.at(age).sway(Beats.wave(age, 3, .9 * Beats.between(age, 6, SunbornGeometry.FLASH_FULL)), 0, 0, 0, 0);
            case SUN_COVER -> COVER.at(age);
            case SUN_THROW -> THROW.at(age);
            case SUN_CRESCENT -> CRESCENT.at(age);
            case SUN_STEP -> STEP.at(age);
            case SUN_CALL -> CALL.at(age);
            case SUN_ARRAY -> ARRAY.at(age).sway(Beats.wave(age, 24, 1.2) * Beats.settled(age, 12), 0, 0, 0, 0);
            case SUN_ZENITH -> ZENITH.at(age);
            case SUN_GIVE -> GIVE.at(age);
            case SUN_HOVER -> HOVER.at(age).sway(Beats.wave(age, 42, 1.8) * Beats.settled(age, 6), Beats.wave(age, 64, 4) * Beats.settled(age, 6), 0, 0, 0);
            case SUN_AWAKEN -> AWAKEN.at(age).sway(age < AWAKENED ? Beats.wave(age, 3.4F, .2 + 1.2 * Beats.between(age, 0, AWAKENED)) : 0, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
