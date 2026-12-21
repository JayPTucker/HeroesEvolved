package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How bodies move in Sylar's death (docs/the-living-seal.md, "His death and the black hole"): the last cut, which runs
 * him through face to face the way he ran Peter through from behind, the burst that throws its striker off the blade,
 * the wound, and everyone's fight against the hole's inrush until it sweeps them off their feet. The arms are in
 * {@code client/CutPoses}; whole-body turns (the throw, the tumble) in {@code render/FightingStylePoseRenderer}. Every
 * beat is a tick of {@link LastCutGeometry} or {@link HoleGeometry}, counted from when the gesture is shown, so the body
 * lands on the server's beats. Shapes come from the animation skill's references/shapes.md.
 */
public final class LastCutMotion {
    private LastCutMotion() {}

    // The stab: shown as the striker appears before him (LastCutGeometry.BLINK_IN).

    /** Driven in by here (the thrust lands), settled behind the blade by the next. */
    public static final float DRIVEN = LastCutGeometry.THRUST - LastCutGeometry.BLINK_IN, SETTLED = DRIVEN + 8;
    /** He takes hold of the blade here; it heats from the next; it bursts at the last. */
    public static final float GRIPPED = LastCutGeometry.GRAB - LastCutGeometry.BLINK_IN,
            HEATING = LastCutGeometry.HEAT - LastCutGeometry.BLINK_IN, BURST = LastCutGeometry.BLAST - LastCutGeometry.BLINK_IN;
    /** Straining hardest against him by here, as it heats in his hands. */
    public static final float STRAINING = HEATING + 14;

    // The throw: shown at the burst.

    /** Down on the back, up on one knee: as long as the throw is shown. */
    public static final float LANDED = LastCutGeometry.LANDED - LastCutGeometry.BLAST, RISING = LANDED + 7,
            KNELT = LastCutGeometry.WOUNDED - LastCutGeometry.BLAST;

    // The inrush: shown as the hole turns them (HoleGeometry.INRUSH_FROM).

    /** Turned and braced by here; a jolt back every {@link HoleGeometry#JOLT_EVERY} after. */
    public static final float BRACED = 6;

    /** Coiled behind the blade as they appear: turned in, low, the weight back. */
    private static final BodyPose COILED = BodyPose.torso(4, -24, 0).hips(0, -1).stand(1.5, -3, 1.5, 3.5).head(-4, .6);
    /** Driven in: the whole body behind the blade, square to him (two hands on it), hips through, the lead foot far ahead. */
    private static final BodyPose DRIVE = BodyPose.torso(18, 8, 0).hips(0, 2.6).stand(1.5, -6.5, 1.5, 5).head(-6, .3).aim(1, 0);
    /** Leaning into the blade as he holds it, both hands still on the grip: the weight forward, the chin down, shaking. */
    private static final BodyPose STRAIN = BodyPose.torso(22, 6, 0).hips(0, 2.8).stand(1.8, -7, 1.8, 5.5).head(8, .3).aim(1, 0);

    private static final Beats STAB = Beats
            .from(COILED)
            .to(DRIVEN, DRIVE, Ease.DRIVE)
            .to(SETTLED, BodyPose.torso(14, 6, 0).hips(0, 2.2).stand(1.5, -6.5, 1.5, 5).head(4, .3).aim(1, 0), Ease.SMOOTH)
            .hold(GRIPPED)
            // He has it: a start, the head up.
            .to(GRIPPED + 3, BodyPose.torso(10, 6, 0).hips(0, 1.8).stand(1.5, -6.5, 1.5, 5).head(-8, .3).aim(1, 0), Ease.SNAP)
            .hold(HEATING)
            .to(STRAINING, STRAIN, Ease.SMOOTH)
            .hold(BURST);

    /** Flung off it, arched and open (thrown back in the air: the whole body's pitch is the renderer's). */
    private static final BodyPose FLUNG = BodyPose.torso(-24, 0, 0).hips(0, .4).stand(2.5, -3, 2.5, 3).head(-16, 0);
    /** Folded over the shards on one knee (the back knee down: a long stance with the hips dropped to it). */
    private static final BodyPose ON_KNEE = BodyPose.torso(30, -6, 0).hips(0, -.5).stand(2, -9.5, 2, 8).head(16, .3);

    private static final Beats THROWN = Beats
            .from(FLUNG)
            .hold(LANDED - 2)
            // Down on the back: flat, the head knocked back.
            .to(LANDED, BodyPose.torso(-6, 0, 0).head(-10, 0), Ease.SNAP)
            .hold(RISING)
            // Rolled up onto the knee, folded over the chest.
            .to(KNELT, ON_KNEE, Ease.SMOOTH);

    /** An arm across the face, turned from the burst, the weight thrown back off the lead foot. */
    private static final Beats FLINCH = Beats
            .from(BodyPose.NONE)
            .to(2, BodyPose.torso(-8, -30, 4).hips(0, -1.2).stand(2, -4, 2, 3).head(-6, .6), Ease.SNAP)
            .hold(10)
            .to(18, BodyPose.torso(4, -12, 0).hips(0, -.4).stand(1.5, -3, 1.5, 2.5).head(4, .4), Ease.SMOOTH);

    /** Leaning hard away from the hole behind them, the back foot braced far behind, the head down. */
    private static final BodyPose LEANING = BodyPose.torso(30, 8, 0).hips(0, -2.2).stand(2, -8, 2, 7).head(18, .1);

    private static final Beats RESIST = Beats
            .from(BodyPose.torso(6, 0, 0).stand(1.5, -3, 1.5, 3).head(-10, .2))
            .to(BRACED, LEANING, Ease.SNAP);

    /** Off the feet: arched back, the head thrown back (the tumble is the renderer's). */
    private static final BodyPose OFF = BodyPose.torso(-20, 0, 0).head(-14, .2);

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case END_STAB -> {
                // Straining as the blade heats in his hands: a shake that grows to the burst.
                double shake = 1.4 * Beats.between(age, HEATING, BURST);
                yield STAB.at(age).sway(Beats.wave(age, 1.6F, shake), Beats.wave(age, 2.2F, shake * .6), 0, 0, 0);
            }
            case END_THROWN -> THROWN.at(age);
            // Breathing hard over the wound, a shudder now and then.
            case END_WOUNDED -> ON_KNEE.sway(Beats.wave(age, 36, 2.5) + Beats.wave(age, 3.1F, .8 * Math.max(0, Math.sin(age * .13))),
                    Beats.wave(age, 53, 2), 0, 0, 0);
            case END_FLINCH -> FLINCH.at(age);
            case END_RESIST -> {
                // Every jolt yanks them back and up out of the lean; they throw their weight forward into it again.
                float jolt = age < BRACED ? 0 : Beats.jolt((age - BRACED) % HoleGeometry.JOLT_EVERY, 0, HoleGeometry.JOLT_EVERY * .8F);
                yield RESIST.at(age).sway(-22 * jolt + Beats.wave(age, 2.3F, 1.2), Beats.wave(age, 3.7F, 3), Beats.wave(age, 2.9F, 2),
                        0, 1.6 * jolt);
            }
            case END_SWEPT -> OFF.sway(Beats.wave(age, 5, 8), 0, Beats.wave(age, 7, 10), 0, 0);
            default -> BodyPose.NONE;
        };
    }
}
