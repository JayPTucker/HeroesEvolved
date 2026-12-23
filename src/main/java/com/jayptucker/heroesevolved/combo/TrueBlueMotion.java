package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.combo.TrueBlueGeometry.*;

/**
 * How the two who fire True Blue ({@link TrueBlue}) move: a hand held out to the other and left there; the two stepping
 * in shoulder to shoulder with their inside hands together; drawn back and down round it as it turns blue; then driven
 * forward behind it and leaning in against its push. Every shape is for the inside arm being the main one; the
 * {@code _OFF} gestures are the same in the mirror. Arms: {@code client/TrueBluePoses}.
 */
public final class TrueBlueMotion {
    private TrueBlueMotion() {}

    /** The hand held out is there by here. */
    public static final float OUT = 6;

    private static final Beats OFFER = Beats
            .from(BodyPose.torso(2, -6, 0).stand(.8, -2.5, .8, 2.5))
            .to(OUT, BodyPose.torso(7, 20, 4).hips(.5, .8).stand(1, -4, 1, 3.5).head(4, .1).aim(1, 0), Ease.SMOOTH);

    /** In beside them; down round the light as it gathers; thrown forward as it goes; braced into it for as long as it lasts. */
    private static final Beats CLASP = Beats
            .from(BodyPose.torso(4, 8, 2).stand(1, -3, 1, 3).aim(1, 0))
            .to(JOIN, BodyPose.torso(5, 14, 5).hips(.6, .2).stand(1.4, -4, 1.6, 3.5).head(6, .2).aim(1, 0), Ease.SMOOTH)
            .to(FIRE - 12, BodyPose.torso(16, 4, 7).hips(.4, -1.2).stand(2, -5.5, 2.2, 4).head(4, .2).aim(1, 0), Ease.SMOOTH)
            .to(FIRE - 1, BodyPose.torso(-8, -8, 3).hips(.2, -2).stand(2.2, -6.5, 2.4, 3.5).head(-2, .2).aim(1, 0), Ease.SMOOTH)
            .to(FIRE + 1.5F, BodyPose.torso(24, 20, 6).hips(.4, 1.8).stand(2.4, -8, 2.2, 6.5).head(-10, .1).aim(1, 0), Ease.DRIVE)
            .to(FIRE + 6, BodyPose.torso(14, 15, 6).hips(.4, .4).stand(2.4, -8, 2.2, 6.5).head(-4, .1).aim(1, 0), Ease.SMOOTH)
            .to(SPENT, BodyPose.torso(20, 17, 7).hips(.4, .9).stand(2.4, -8, 2.2, 6.5).head(-4, .1).aim(1, 0), Ease.SMOOTH);

    /** The push is gone all at once: they stumble a half step after it and straighten up, apart. */
    private static final Beats PART = Beats
            .from(BodyPose.torso(16, 16, 6).hips(.4, .6).stand(2, -7, 2, 6).head(-4, .1).aim(1, 0))
            .to(3, BodyPose.torso(-12, -14, -4).hips(-.4, -1.2).stand(1.6, -6, 1.6, 4).head(4, .2).aim(1, 0), Ease.SNAP)
            .to(PARTS, BodyPose.torso(3, -2, 0).stand(1, -2.5, 1, 2.5).head(2, .1).aim(1, 0), Ease.SMOOTH);

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case BLUE_OFFER -> OFFER.at(age).sway(Beats.wave(age, 34, 1.2) * Beats.settled(age, OUT), 0, Beats.wave(age, 58, 1.2) * Beats.settled(age, OUT), 0, 0);
            case BLUE_CLASP -> clasp(age);
            case BLUE_CLASP_OFF -> clasp(age).mirrored();
            case BLUE_PART -> PART.at(age);
            case BLUE_PART_OFF -> PART.at(age).mirrored();
            default -> BodyPose.NONE;
        };
    }

    /** What it takes out of them to hold it in, and then to hold on to it. */
    private static BodyPose clasp(float age) {
        double strain = age < FIRE ? .9 * Beats.between(age, BLUE - 8, FIRE) : .7 * Beats.settled(age, FIRE + 2);
        return CLASP.at(age).sway(Beats.wave(age, 3.2F, strain) + Beats.wave(age, 26, 1.2 * Beats.settled(age, FIRE + 6)), 0, Beats.wave(age, 5.3F, strain * .6), 0, 0);
    }
}
