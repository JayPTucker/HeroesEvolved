package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

import static com.jayptucker.heroesevolved.reborn.BeamGeometry.*;

/**
 * How the two of them reach for Guynorman's tracker, and what it does to them (docs/volume-two-chapter-one.md, "The tracker"):
 * one gesture on {@link BeamGeometry}'s beats, for whoever reaches with their main hand, with the other one, or, alone, with
 * both. The arms are {@code client/RebornPoses}'.
 */
public final class RebornMotion {
    private RebornMotion() {}

    /** The film's tick the gesture starts on. */
    public static final int STARTS = REACH - 6;
    /** When, by the gesture's own clock: their hands meet, they try to let go, it goes off, it lets go of them, everybody looks. */
    public static final float ON = MEET - STARTS, PULL = HELD - STARTS, FIRES = OFF - STARTS, FREE = SPENT - 6 - STARTS, STILL = LOOKS - STARTS;
    public static final int LASTS = END - STARTS;

    /** Leaning in over the table; hauling back on an arm that won't come; blown against it, and held there; let go of, and looking. */
    private static final Beats TOUCH = Beats
            .from(BodyPose.torso(0, 0, 0).stand(.6, 0, .6, 0))
            .to(ON, BodyPose.torso(17, 13, 2).hips(0, 1.6).stand(1.1, 1.4, 1.2, -2.2).head(-4, .1).aim(1, 1), Ease.SMOOTH)
            .to(PULL, BodyPose.torso(15, 12, 2).hips(0, 1.4).stand(1.1, 1.4, 1.2, -2.2).head(-2, .1).aim(1, 1), Ease.SMOOTH)
            .to(PULL + 6, BodyPose.torso(-3, 20, 5).hips(-.4, -1.5).stand(1.6, 2.6, 1.8, -3.6).head(6, 0).aim(1, 1), Ease.SNAP)
            .to(FIRES - 1, BodyPose.torso(4, 17, 4).hips(-.2, -.6).stand(1.6, 2.6, 1.8, -3.6).head(5, 0).aim(1, 1), Ease.SMOOTH)
            .to(FIRES + 3, BodyPose.torso(-15, 9, 3).hips(0, -2).stand(1.9, 3.4, 2.1, -5.2).head(9, 0).aim(1, 1), Ease.SNAP)
            .to(FREE, BodyPose.torso(-9, 10, 2).hips(0, -1.2).stand(1.9, 3.2, 2.1, -4.8).head(4, 0).aim(1, 1), Ease.SMOOTH)
            .to(FREE + 5, BodyPose.torso(-5, -12, -2).hips(0, -1.4).stand(1.2, .4, 1.4, -2.2).head(3, .2), Ease.SNAP)
            .to(FREE + 20, BodyPose.torso(6, 2, 0).stand(.9, .2, 1, -.8).head(9, .2), Ease.SMOOTH)
            .to(STILL, BodyPose.torso(3, 0, 0).stand(.7, 0, .7, -.4).head(4, 0), Ease.SMOOTH);

    /** How hard it shakes them at {@code age}: more and more until it goes off, and all the while it does. */
    public static float shakes(float age) {
        return Beats.settled(age, PULL) * .35F + .65F * Beats.move(age, PULL + 6, FIRES + 2, Ease.SMOOTH) - (age > FREE ? 1 : 0) * (.35F * Beats.settled(age, PULL) + .65F);
    }

    public static BodyPose body(ArmPose pose, float age) {
        BodyPose touch = TOUCH.at(age).sway(Beats.wave(age, 2.3F, 1.3) * shakes(age), Beats.wave(age, 3.1F, 1.1) * shakes(age), 0, 0, 0);
        return switch (pose) {
            // The same reached for with the other hand: turned the other way.
            case RB_TOUCH_OFF -> new BodyPose(touch.fold(), -touch.turn(), -touch.tilt(), -touch.side(), touch.rise(), touch.ahead(), touch.feet(), touch.offOut(), touch.offAhead(),
                    touch.mainOut(), touch.mainAhead(), touch.nod(), touch.follow(), touch.offAim(), touch.mainAim());
            case RB_TOUCH_BOTH -> new BodyPose(touch.fold(), touch.turn() * .15F, 0, 0, touch.rise(), touch.ahead(), touch.feet(), touch.mainOut(), touch.mainAhead(),
                    touch.offOut(), touch.offAhead(), touch.nod(), touch.follow(), 1, 1);
            default -> touch;
        };
    }
}
