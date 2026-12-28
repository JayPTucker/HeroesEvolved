package com.jayptucker.heroesevolved.relic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.relic.RelicGeometry.*;

/**
 * How a body moves with something in its hands that is stronger than it is, and not its own: carefully, and then carried along by it. The hilt is
 * felt for behind the back without looking; the compass is bent over, read, and goes, and the arm goes before the rest does; the lens is heavy, and
 * goes up in both hands. Arms: {@code client/RelicPoses}.
 */
public final class RelicMotion {
    /** The hilt: the hand is on it by here, and leaves it here. */
    public static final float FOUND = 3, LEFT = 9;
    public static final int HILT_TICKS = 16;
    /** The needle: the arm is out straight by here. */
    public static final float GONE = NEEDLE_SETTLES + 2;

    /** The shoulder goes back after the hand, the eyes stay in front; a jerk as it turns over, and they stand as if they might come apart. */
    private static final Beats HILT = Beats
            .from(BodyPose.torso(3, -8, 0).stand(1, -2, 1.4, 2.5))
            .to(FOUND, BodyPose.torso(9, -34, -4).hips(-.5, .4).stand(1.4, -2.5, 1.6, 3.5).head(4, .9), Ease.SMOOTH)
            .hold(APART_TURNED - .5F)
            .to(APART_TURNED + 1, BodyPose.torso(-7, -20, 3).hips(.3, -.5).lift(.4).stand(2, -2.5, 2, 3).head(-10, .6), Ease.SNAP)
            .to(HILT_TICKS, BodyPose.torso(0, 0, 0).stand(1, -1.5, 1, 1.5), Ease.SMOOTH);

    /** Bent over it to read it; a hop of the needle, and the whole of them is pulled out long behind one arm. */
    private static final Beats NEEDLE = Beats
            .from(BodyPose.torso(4, 6, 0).stand(1, -2, 1, 2).head(10, .3))
            .to(4, BodyPose.torso(16, 14, 2).hips(0, -.4).stand(1.2, -2.5, 1.2, 2.5).head(26, .2), Ease.SMOOTH)
            .hold(NEEDLE_SETTLES - 1)
            .to(GONE, BodyPose.torso(38, 30, 4).hips(0, 1.6).stand(1, -6, 1, 5).head(-24, .5), Ease.SNAP)
            .to(GONE + 8, BodyPose.torso(48, 24, 3).hips(0, 1.4).stand(1, -6, 1, 5).head(-34, .5), Ease.SMOOTH);

    /** Knees bent under it, then up under it; they turn with the light as far as their feet let them, and bring it down again. */
    private static final Beats LENS = Beats
            .from(BodyPose.torso(14, 0, 0).hips(0, -.4).stand(2.4, -2, 2.4, 2).head(10, .2))
            .to(LAMP_RAISED - 2, BodyPose.torso(-10, -26, -2).hips(0, .3).stand(3, -2.6, 3, 2.6).head(-14, .2), Ease.DRIVE)
            .hold(LAMP_RAISED)
            .to(LAMP_RAISED + LAMP_ROUND, BodyPose.torso(-10, 30, 3).hips(0, .3).stand(3, -2.6, 3, 2.6).head(-14, .2), Ease.SMOOTH)
            .to(LAMP_TICKS, BodyPose.torso(6, 4, 0).stand(1.4, -1.6, 1.4, 1.6).head(6, .4), Ease.SMOOTH);

    private RelicMotion() {}

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case RELIC_HILT -> HILT.at(age);
            case RELIC_NEEDLE -> age < GONE ? NEEDLE.at(age) : NEEDLE.at(age).sway(Beats.wave(age, 17, 2.5), Beats.wave(age, 23, 5), Beats.wave(age, 13, 4), 0, 0);
            case RELIC_LENS -> LENS.at(age);
            default -> BodyPose.NONE;
        };
    }
}
