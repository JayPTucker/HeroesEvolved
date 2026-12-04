package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How someone who hides and holds force fields moves: careful, as if the shield in front of them could break. Side-on
 * behind the forearms, chin tucked, the weight on the back foot; every strong move is the same three beats: gathered in
 * behind the arms, a low step and a push with the hips behind it, then leaning into the field as if it pushes back.
 * Three families: the lens in a fight (jab, cross, a palm to the floor, the slide), fields (shield, push, build, bubble,
 * crush, nova, the awakening) and light (veil, split, disperse), where the body draws in small to be overlooked. The
 * arms are in {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the
 * animation skill's references/shapes.md.
 */
public final class ForceMotion {
    /** A move made on the key press is through by here. */
    public static final float ARRIVED = 1.2F;
    /** The push: the hands drawn in by here, then driven out by here (the arms' own draw and thrust). */
    public static final float DRAWN = 2, PUSHED = 4;
    /** Raising a wall: the hands have swept up and out by here. */
    public static final float RAISED = 10;
    /** Crushing a bubble: the hands have closed by here. */
    public static final float CLOSED = 8;
    /** The nova: gathered in behind crossed arms by here, then flung open between these (the server's windup). */
    public static final float GATHERED = 12, FLUNG = ForceFieldService.NOVA_WINDUP, OPENED = FLUNG + 3;
    /** The awakening: sheltered behind crossed forearms until here (the awakening's charge, in ticks), then thrown open. */
    public static final int AWAKENED = 40;

    /** The guard every fighting move comes back to: side-on, sheltering behind the lead forearm, chin tucked. */
    private static final BodyPose GUARD = BodyPose.torso(6, -12, -2).hips(-.3, -.5).stand(2, -5, 2, 4).head(6, .2);

    // The lens in a fight: short and careful, never overreaching.

    /** The rear hand out along the look on a short step, then straight back behind the guard. */
    private static final Beats CROSS = Beats
            .from(GUARD)
            .to(ARRIVED, BodyPose.torso(10, 22, 3).hips(.2, .7).stand(1.5, -6, 1.5, 5).head(2, .1).aim(1, 0), Ease.SNAP)
            .hold(3)
            .to(8, GUARD, Ease.SMOOTH);

    /** A palm to the floor: down on one knee behind the other forearm, head up on the foe. */
    private static final Beats GROUND = Beats
            .from(GUARD)
            .to(1.5F, BodyPose.torso(52, 16, 8).stand(1.5, -8, 2.5, 7).head(-22, .1).aim(1, 0), Ease.SNAP)
            .hold(10)
            .to(14, GUARD, Ease.SMOOTH);

    /** Slid sideways on a lens: ducked behind both forearms, head down. The legs are the dodge's. */
    private static final Beats SIDESTEP = Beats
            .from(BodyPose.torso(6, 0, 0).head(4, .1))
            .to(ARRIVED, BodyPose.torso(16, 0, 0).head(10, .2), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(4, 0, 0), Ease.SMOOTH);

    /** The Bounce: thrown up off a pane and over backward (the turn is the renderer's), tucked tight round the knees,
     *  chin down, then opened out to land. The legs are the flip's. */
    private static final Beats FLIP = Beats
            .from(BodyPose.torso(8, 0, 0).head(6, .1))
            .to(2, BodyPose.torso(26, 0, 0).head(16, .2), Ease.SNAP)
            .hold(9)
            .to(13, BodyPose.torso(6, 0, 0).head(4, .1), Ease.SMOOTH);

    // Fields: gathered in, a low step and a push, then leaning into it.

    /** Holding a shield: side-on and low behind it, weight back, leaning a little into it as it takes the pressure. */
    private static final Beats SHIELD = Beats
            .from(BodyPose.torso(4, -6, 0).stand(2, -4.5, 2, 4))
            .to(4, BodyPose.torso(10, -14, -3).hips(-.4, -.6).stand(2.5, -6, 2.5, 4.5).head(8, .3), Ease.SMOOTH);

    /** Gathered in behind the hands, then a low step and a push with the hips behind it, then leaning into it. */
    private static final Beats PUSH = Beats
            .from(BodyPose.torso(8, -12, -2).hips(-.3, -.6).stand(2, -5, 2, 4).head(6, .2))
            .hold(DRAWN)
            .to(PUSHED, BodyPose.torso(18, 10, 3).hips(0, 1.4).stand(1.5, -8, 1.5, 6).head(-6, 0).aim(1, 1), Ease.DRIVE)
            .hold(6)
            .to(12, BodyPose.torso(10, 2, 0).hips(0, .4).stand(2, -5.5, 2, 4.5), Ease.SMOOTH);

    /** Raising a wall: from low and gathered, rising tall with it as the hands sweep it up. */
    private static final Beats BUILD = Beats
            .from(BodyPose.torso(16, 0, 0).hips(0, -.4).stand(2.5, -5, 2.5, 4).head(4, .2))
            .to(RAISED, BodyPose.torso(-8, 0, 0).hips(0, .3).lift(.6).stand(2.5, -4, 2.5, 3.5).head(-14, .2), Ease.SMOOTH)
            .hold(12)
            .to(14, BodyPose.torso(0, 0, 0).stand(2, -4.5, 2, 4), Ease.SMOOTH);

    /** Sealing someone in a bubble: the hand reaching for them, the body turned in behind it, the other arm up. */
    private static final Beats BUBBLE = Beats
            .from(BodyPose.torso(4, -6, -2).stand(2, -4.5, 2, 4))
            .to(6, BodyPose.torso(10, 20, 3).hips(.2, .7).stand(1.5, -6, 2, 5).head(-2, .1).aim(1, 0), Ease.SMOOTH);

    /** Crushing it: leaning in as the hands close, as if the field fights back. */
    private static final Beats CRUSH = Beats
            .from(BodyPose.torso(6, 0, 0).stand(2, -5, 2, 4.5).aim(1, 1))
            .to(CLOSED, BodyPose.torso(22, 0, 0).hips(0, .8).stand(2.5, -8, 2.5, 6).head(-8, 0).aim(1, 1), Ease.SMOOTH);

    /** The nova: gathered in tight behind crossed arms, then thrown open, chest up, on the server's tick. */
    private static final Beats NOVA = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2, -4, 2, 3.5))
            .to(GATHERED, BodyPose.torso(26, 0, 0).hips(0, -.4).stand(2.5, -4, 2.5, 3.5).head(16, .4), Ease.SMOOTH)
            .hold(FLUNG)
            .to(OPENED, BodyPose.torso(-16, 0, 0).hips(0, .4).lift(.8).stand(3, -3.5, 3, 3.5).head(-14, 0), Ease.SNAP)
            .hold(OPENED + 5)
            .to(OPENED + 11, BodyPose.torso(2, 0, 0).stand(2, -4.5, 2, 4), Ease.SMOOTH);

    /**
     * The first field: sheltered behind crossed forearms, folded small and shaking harder as it builds, then thrown
     * open as it bursts out of them, and held there.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(28, 0, 0).hips(0, -.4).stand(2.5, -3.5, 2.5, 3).head(18, .5))
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-16, 0, 0).hips(0, .4).lift(1).stand(3, -3, 3, 3).head(-12, 0), Ease.SNAP);

    // Light: drawn in small to be overlooked, or opened out as it scatters.

    /** The veil: shoulders drawn in, head down, small and still, as the light closes over. */
    private static final Beats VEIL = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(8, BodyPose.torso(14, 0, 0).hips(0, -.3).stand(1, -3, 1, 2.5).head(14, .4), Ease.SMOOTH);

    /** The split: a step aside off the copy, turned away from it. */
    private static final Beats SPLIT = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .to(6, BodyPose.torso(6, -16, -6).hips(1, -.2).stand(2.5, -4, 1.5, 3.5).head(4, .3), Ease.SMOOTH)
            .hold(10)
            .to(14, BodyPose.torso(2, -4, -2).hips(.4, 0).stand(2, -3.5, 1.5, 3), Ease.SMOOTH);

    /** Disperse: thrown open as the light breaks off them, chest up. */
    private static final Beats DISPERSE = Beats
            .from(BodyPose.torso(10, 0, 0).stand(2, -3.5, 2, 3).head(6, .2))
            .to(4, BodyPose.torso(-12, 0, 0).hips(0, .3).lift(.6).stand(2.5, -3.5, 2.5, 3).head(-10, 0), Ease.SNAP)
            .hold(10)
            .to(16, BodyPose.torso(0, 0, 0).stand(2, -3.5, 2, 3), Ease.SMOOTH);

    private ForceMotion() {}

    /** Trembling as a field pushes back, faded in once the shape has settled. */
    private static BodyPose strained(BodyPose shape, float age, float from, double size) {
        return shape.sway(Beats.wave(age, 1.8F, size) * Beats.settled(age, from), 0, Beats.wave(age, 2.6F, size * .6) * Beats.settled(age, from), 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case FORCE_CROSS -> CROSS.at(age);
            case FORCE_JAB -> CROSS.at(age).mirrored();
            case FORCE_GROUND -> GROUND.at(age);
            case FORCE_SIDESTEP -> SIDESTEP.at(age);
            case FORCE_FLIP -> FLIP.at(age);
            // The field takes the pressure: a slow lean in and out under it.
            case FORCE_SHIELD -> SHIELD.at(age).sway(Beats.wave(age, 30, 2.5) * Beats.settled(age, 4), 0, 0, 0, 0);
            case FORCE_PUSH -> PUSH.at(age);
            case FORCE_BUILD -> BUILD.at(age);
            case FORCE_BUBBLE -> BUBBLE.at(age);
            case FORCE_CRUSH -> strained(CRUSH.at(age), age, 2, .3 + .9 * Beats.between(age, 0, CLOSED));
            case FORCE_NOVA -> age < FLUNG ? strained(NOVA.at(age), age, 0, .2 + 1.2 * Beats.between(age, 0, FLUNG)) : NOVA.at(age);
            case FORCE_AWAKEN -> age < AWAKENED ? strained(AWAKEN.at(age), age, 0, .3 + 1.5 * Beats.between(age, 0, AWAKENED))
                    : AWAKEN.at(age);
            case OPTICAL_VEIL -> VEIL.at(age);
            case OPTICAL_SPLIT -> SPLIT.at(age);
            case OPTICAL_DISPERSE -> DISPERSE.at(age);
            default -> BodyPose.NONE;
        };
    }
}
