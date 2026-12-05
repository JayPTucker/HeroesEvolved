package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How a body lays a coat on a tool and calls up armour. The beats are {@link ConjureGeometry}'s, which the server and
 * the art keep too, so the free palm finishes its stroke along the tool as the coat closes ({@link ConjureGeometry#COAT})
 * and the arms are flung down exactly as the first plate is called up ({@link ConjureGeometry#FLASH}).
 *
 * <p>Each element moves in its own temper, like its power's fighting body: Frost is calm and upright (the ice obeys a
 * still hand), Flame breathes in and lets the breath out into the stroke, Charge is loose and twitchy, and Stone sinks
 * its weight and stamps. The arms are in {@code client/ConjurePoses}; they leave the legs alone, so these set
 * {@code stand}. Shapes come from the animation skill's references/shapes.md.</p>
 */
public final class ConjureMotion {
    /** Coat: the tool is raised across the chest by here; the free palm starts its stroke at {@code STROKE}. */
    public static final float RAISED = 4, STROKE = 3;
    /** Coat: let go of from here, back at ease by the end of the gesture. */
    public static final float EASING = ConjureGeometry.COAT + 1, EASED = ConjureGeometry.COAT_GESTURE - 2;
    /** Mail: the arms are crossed over the chest by here, then flung down and out by {@link ConjureGeometry#FLASH}. */
    public static final float CROSSED = 5;
    /** Mail: standing tall as the plates climb, at ease by the end. */
    public static final float RISEN = ConjureGeometry.FLASH + 6, SETTLED = ConjureGeometry.ARMOR_GESTURE - 2;

    private ConjureMotion() {}

    private static final BodyPose AT_EASE = BodyPose.torso(2, 0, 0).stand(1, -1, 1, 1);

    // Coats: the tool brought up to the eye and stroked from grip to tip.

    /** Frost: upright and still, looking down the tool as the palm runs along it. */
    private static final Beats FROST_COAT = Beats
            .from(AT_EASE)
            .to(RAISED, BodyPose.torso(4, -14, 0).head(12, .5).stand(1.5, -2, 1.5, 2), Ease.SMOOTH)
            .hold(EASING)
            .to(EASED, AT_EASE, Ease.SMOOTH);

    /** Flame: a breath drawn in with the tool raised, let out into the stroke, the hips pushing after the palm. */
    private static final Beats FLAME_COAT = Beats
            .from(AT_EASE)
            .to(STROKE, BodyPose.torso(-4, -18, -2).hips(0, -.3).head(4, .5).stand(1.5, -3, 1.5, 2.5), Ease.SMOOTH)
            .to(ConjureGeometry.COAT, BodyPose.torso(10, -4, 2).hips(0, .5).head(12, .4).stand(1.5, -3.5, 1.5, 3), Ease.SNAP)
            .to(EASED, AT_EASE, Ease.SMOOTH);

    /** Charge: loose, the shoulders up a little, a twitch as the current takes. */
    private static final Beats CHARGE_COAT = Beats
            .from(AT_EASE)
            .to(RAISED, BodyPose.torso(6, -16, -3).hips(-.2, .1).head(10, .5).stand(1.5, -2.5, 1.5, 2), Ease.SMOOTH)
            .to(ConjureGeometry.COAT, BodyPose.torso(8, -10, 2).head(8, .4).stand(1.5, -2.5, 1.5, 2), Ease.SMOOTH)
            .to(ConjureGeometry.COAT + 1, BodyPose.torso(-2, -6, -2).head(2, .3).stand(1.5, -2.5, 1.5, 2), Ease.SNAP)
            .to(EASED, AT_EASE, Ease.SMOOTH);

    /** Stone: sunk into a wide stance, the weight down, the palm pressing the rock on like clay. */
    private static final Beats STONE_COAT = Beats
            .from(AT_EASE)
            .to(RAISED, BodyPose.torso(12, -14, 0).hips(0, -.7).head(10, .5).stand(3, -2.5, 3, 2.5), Ease.SMOOTH)
            .to(ConjureGeometry.COAT, BodyPose.torso(16, -6, 0).hips(0, -.9).head(14, .4).stand(3, -2.5, 3, 2.5), Ease.SMOOTH)
            .hold(EASING)
            .to(EASED, AT_EASE, Ease.SMOOTH);

    // Mail: arms crossed to gather it, flung down and out to call it up, then standing tall as it climbs the body.

    /** Rime Mail: drawn in on itself, then opened up and lifted as the ice climbs from the feet to the crown. */
    private static final Beats RIME_MAIL = Beats
            .from(AT_EASE)
            .to(CROSSED, BodyPose.torso(16, 0, 0).hips(0, -.4).head(14, 0).stand(1, -1, 1, 1), Ease.SMOOTH)
            .to(ConjureGeometry.FLASH, BodyPose.torso(-8, 0, 0).hips(0, .2).head(-6, 0).stand(2.5, -1, 2.5, 1), Ease.SNAP)
            .to(RISEN, BodyPose.torso(-12, 0, 0).hips(0, .4).head(-14, 0).stand(2, -1, 2, 1), Ease.SMOOTH)
            .to(SETTLED, AT_EASE, Ease.SMOOTH);

    /** Bedrock Mail: hunched over the crossed arms, then a stamp that drops the hips as the arms drive down; rising slowly under the weight. */
    private static final Beats BEDROCK_MAIL = Beats
            .from(AT_EASE)
            .to(CROSSED, BodyPose.torso(20, 0, 0).hips(0, -.3).head(16, 0).stand(1.5, -1, 1.5, 1), Ease.SMOOTH)
            .to(ConjureGeometry.FLASH, BodyPose.torso(14, 0, 0).hips(0, -1.3).head(6, 0).stand(3.5, -1.5, 3.5, 1.5), Ease.SNAP)
            .hold(ConjureGeometry.FLASH + 3)
            .to(RISEN + 3, BodyPose.torso(-6, 0, 0).hips(0, .1).head(-8, 0).stand(3, -1, 3, 1), Ease.SMOOTH)
            .to(SETTLED, AT_EASE.hips(0, -.1), Ease.SMOOTH);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case CRYO_COAT -> FROST_COAT.at(age);
            case FIRE_COAT -> FLAME_COAT.at(age);
            // The current jitters through the shoulders while it is laid on.
            case ELECTRO_COAT -> CHARGE_COAT.at(age).sway(Beats.wave(age, 1.3F, .8) * Beats.between(age, STROKE, EASING), 0, 0, 0, 0);
            case EARTH_COAT -> STONE_COAT.at(age);
            case CRYO_MAIL -> RIME_MAIL.at(age);
            case EARTH_MAIL -> BEDROCK_MAIL.at(age).sway(Beats.jolt(age, ConjureGeometry.FLASH, 3) * 3, 0, 0, 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
