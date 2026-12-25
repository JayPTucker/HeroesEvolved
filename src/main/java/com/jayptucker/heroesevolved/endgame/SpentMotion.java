package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import net.minecraft.util.Mth;

/**
 * How a body moves out of lives in the End ({@link Spent}): the knee going from under them, a fist on the ground and the
 * other arm over the raised knee, breathing so hard that all of them moves with it; getting up off it again; and hung in
 * the air in Sylar's hold, with everybody else ({@link UndoneGeometry}). The arms are in {@code client/CutPoses}.
 */
public final class SpentMotion {
    private SpentMotion() {}

    /** The knee hits the ground; the fist after it; and they have settled over it. */
    public static final float KNEE = 6, FIST = 9, SETTLED = 17;
    /** One whole breath, in and out: gasped at first, and slower once they have {@link #CALMER}. */
    public static final float BREATH = 25, CALMER = 160;
    /** Getting up: the push off the knee, and on their feet. */
    public static final float PUSH = 9, UP = 20;
    /** Hung: snatched upright by here, and off the ground, where they fight it. */
    public static final float SNATCHED = 5;

    /** On one knee, all the weight on the fist, the head hanging. */
    static final BodyPose KNELT = BodyPose.torso(56, -16, 8).hips(-.5, 1.8).stand(2.2, -10.2, 2.4, 9.6).head(4, .25);

    private static final Beats DOWN = Beats
            // Hit: the breath gone out of them, the legs going.
            .from(BodyPose.torso(26, 8, -4).hips(0, -2).stand(1.8, -3, 1.8, 3).head(18, .4))
            .to(KNEE, BodyPose.torso(20, -4, 2).hips(0, .4).stand(2.2, -10.2, 2.4, 9.6).head(-10, .4), Ease.DRIVE)
            .to(FIST, BodyPose.torso(68, -20, 11).hips(-.6, 2.2).stand(2.2, -10.2, 2.4, 9.6).head(24, .4), Ease.DRIVE)
            .to(SETTLED, KNELT, Ease.SMOOTH);

    private static final Beats RISE = Beats
            .from(KNELT)
            // The head first; then a hand on the knee, and up off it.
            .to(4, BodyPose.torso(48, -10, 4).hips(0, 1.6).stand(2.2, -10.2, 2.4, 9.6).head(-30, .3), Ease.SMOOTH)
            .to(PUSH, BodyPose.torso(46, 0, 0).hips(0, 2).stand(2, -6.5, 2, 5).head(-14, .3), Ease.SMOOTH)
            .to(UP - 5, BodyPose.torso(14, 6, -3).hips(0, .5).stand(1.8, -2.5, 1.8, 3).head(6, .3), Ease.DRIVE)
            .to(UP, BodyPose.torso(4, 0, 0).stand(1.2, -1, 1.2, 1).head(0, .2), Ease.SMOOTH);

    /** Held up round the ribs: the back arched off it, the head thrown back, nothing under the feet. */
    private static final BodyPose HELD = BodyPose.torso(-9, 5, 3).head(-12, .3);
    private static final Beats HUNG = Beats
            .from(KNELT)
            .to(SNATCHED, BodyPose.torso(-24, -6, -4).head(-34, .5), Ease.SNAP)
            .to(SNATCHED + 9, HELD, Ease.SMOOTH);

    /** How far through this breath they are, -1 (all of it out) to 1 (the chest as full as it goes): in quicker than out. */
    public static float breath(float age) {
        float at = (age % BREATH) / BREATH, in = .38F;
        return at < in ? -Mth.cos(at / in * Mth.PI) : Mth.cos((at - in) / (1 - in) * Mth.PI);
    }
    /** How hard they are breathing at {@code age}: gasping, then only winded. */
    public static float hard(float age) { return Mth.lerp(Beats.between(age, SETTLED, CALMER), 1, .6F) * Beats.between(age, FIST, SETTLED); }

    /** Now and then the head comes up, for a look at the ones still fighting: 0 to 1. */
    public static float looks(float age) {
        float at = age % 170;
        return Beats.move(at, 96, 106, Ease.SMOOTH) * (1 - Beats.move(at, 140, 150, Ease.SMOOTH));
    }

    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case END_SPENT -> {
                float b = breath(age) * hard(age), up = looks(age);
                // (In: the back comes up and opens; out: it all sinks onto the fist.)
                yield DOWN.at(age).sway(-9 * b - 9 * up, 1.6 * b, Beats.wave(age, 61, 1.5), 0, 0).head(6 - 44 * up + 6 * b, .25);
            }
            case END_SPENT_UP -> RISE.at(age);
            case END_HUNG -> {
                float fights = Beats.between(age, SNATCHED, SNATCHED + 6) * (1 - .55F * Beats.between(age, 30, 60));
                yield HUNG.at(age).sway(Beats.wave(age, 9, 5 * fights), Beats.wave(age, 13, 9 * fights), Beats.wave(age, 11, 5 * fights), 0, 0);
            }
            default -> BodyPose.NONE;
        };
    }
}
