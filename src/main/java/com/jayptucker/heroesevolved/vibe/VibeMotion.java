package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;

/**
 * How someone who feels out a frequency and tears it moves: the hand leads, light and searching, until the tear
 * catches and pulls the whole body. Every strong move is the same three beats: the arms cross and the body winds round
 * its middle, both hands pull apart as the hips twist open, then knocked back with one arm still holding the edge.
 * Four families: the hand in a fight (palm, cross, kick, the seam on the ground, the slide, the hop), feeling it out
 * (read, guard, channel, step), tearing (open, lance, lock, rift) and the awakening. The arms are in
 * {@code PowerArmPoses} and {@code FirstPersonArmGeometry}, on the beats below. Shapes come from the animation skill's
 * references/shapes.md.
 */
public final class VibeMotion {
    /** A palm lands on the press and is out by here; every other push is out by {@code PUSHED}. */
    public static final float STRUCK = 3, PUSHED = 6;
    /** A push settles back between these. */
    public static final float SETTLING = 10, SETTLED = 17;
    /** Tearing a breach open: the hands are fully apart by here. */
    public static final float TORN = 9;
    /** Reading a frequency: the hand rises to the eyes between these. */
    public static final float SIGHTING = 7, SIGHTED = 15;
    /** A lock: raised by {@code PUSHED}, then the space collapses between these (the server's warning ends on the last). */
    public static final float FALLING = 12, FALLEN = VibeGeometry.LOCK_WARNING_TICKS + 2;
    /** Rift Fall: arms up by here, then dragged down between these, when the ring is full ({@code RiftFall.WARNING}). */
    public static final float RAISED = 5, DRAGGING = RiftFall.WARNING, DRAGGED = RiftFall.WARNING + 3;
    /** The hop: tucked by here, opened out between these. */
    public static final float TUCKED = 2, OPENING = 6, LANDED = 10;
    /** Channelling: the arm locked out at the tear by here. */
    public static final float REACHED = 4;
    /** A fighting move made on the key press is through by here. */
    public static final float ARRIVED = 1.5F;
    /** The awakening: feeling for the frequency until here (its charge, in ticks), then tearing it open. */
    public static final int AWAKENED = 28;

    /** Where the fighting moves come back to: light on the feet, the lead hand a little out, feeling. */
    private static final BodyPose READY = BodyPose.torso(6, -10, -2).stand(1.5, -4.5, 1.5, 3.5).head(4, .1);

    // The hand in a fight.

    private static final Beats PALM = Beats
            .from(READY)
            .to(2, BodyPose.torso(11, 32, 5).hips(0, .8).stand(0, -5.5, 1, 6).aim(1, 0), Ease.SNAP)
            .hold(5)
            .to(12, READY, Ease.SMOOTH);

    /** Both arms crossed, the body wound round its middle; then pulled apart as the hips twist open. */
    private static final Beats CROSS = Beats
            .from(BodyPose.torso(8, -24, -6).hips(-.3, -.3).stand(1.5, -5, 1.5, 4).head(6, .2))
            .hold(1)
            .to(4, BodyPose.torso(10, 28, 6).hips(.3, 1).stand(1, -6.5, 1, 5).head(-2, .1).aim(1, 1), Ease.SNAP)
            .hold(8)
            .to(14, READY, Ease.SMOOTH);

    /** In through a tear at the side: leaning away from the kick (the turn is the renderer's). The legs are the kick's. */
    private static final Beats KICK = Beats
            .from(BodyPose.torso(4, 0, 0))
            .to(3, BodyPose.torso(-12, 0, 8).head(-6, .1), Ease.SNAP)
            .hold(7)
            .to(12, BodyPose.torso(2, 0, 0), Ease.SMOOTH);

    /** Seam Sweep: a palm slapped flat on the ground, head up on the line it cracks. */
    private static final Beats GROUND = Beats
            .from(READY)
            .to(ARRIVED, BodyPose.torso(62, 30, 12).stand(1.5, -8, 2, 8).head(-22, .1).aim(1, 0), Ease.SNAP)
            .hold(10)
            .to(14, READY, Ease.SMOOTH);

    /** Blinked sideways through a tear: ducked a little, head down. The legs are the dodge's. */
    private static final Beats SIDESTEP = Beats
            .from(BodyPose.torso(6, 0, 0).head(4, .1))
            .to(ARRIVED, BodyPose.torso(14, 0, 0).head(10, .2), Ease.SNAP)
            .hold(3)
            .to(9, BodyPose.torso(4, 0, 0), Ease.SMOOTH);

    /** Breach Hop: thrown head first into a tear behind the crossed forearms, then out of the far one. */
    private static final Beats HOP = Beats
            .from(BodyPose.torso(8, 0, 0).stand(1.5, -4.5, 1.5, 3.5))
            .to(TUCKED, BodyPose.torso(26, 0, 0).hips(0, 1.2).stand(.5, -7, .5, 5).head(4, .1), Ease.SNAP)
            .hold(OPENING)
            .to(LANDED, BodyPose.torso(4, 0, 0).stand(1.5, -4.5, 1.5, 3.5), Ease.SMOOTH);

    // Feeling it out: the hand searches, the body stays light.

    /** Fold Back's step: the lead hand up and out on the step, the other back. */
    private static final Beats STEP = Beats
            .from(READY)
            .to(2, BodyPose.torso(8, 16, 4).hips(.4, .4).stand(1.5, -5, 1.5, 4).head(0, .1), Ease.SNAP)
            .hold(SETTLING)
            .to(SETTLED, READY, Ease.SMOOTH);

    /** Reading: still, the head tipped toward the hand as it rises to the eyes. */
    private static final Beats READ = Beats
            .from(BodyPose.torso(2, 0, 0).stand(1.5, -3.5, 1.5, 3))
            .hold(SIGHTING)
            .to(SIGHTED, BodyPose.torso(4, 8, -4).stand(1.5, -3.5, 1.5, 3).head(-4, .3), Ease.SMOOTH);

    /** Forearms up, a little low, feeling the hit coming. */
    private static final Beats GUARD = Beats
            .from(READY)
            .to(3, BodyPose.torso(14, -8, 0).hips(0, -.3).stand(2.5, -4, 2.5, 3.5).head(10, .3), Ease.SMOOTH);

    /** Holding a tear open with the arm locked straight at it: leaning in against what comes through. */
    private static final Beats CHANNEL = Beats
            .from(BodyPose.torso(8, 4, 0).stand(1.5, -5, 1.5, 4))
            .to(REACHED, BodyPose.torso(19, 9, 2).stand(1.5, -7.5, 1.5, 7).head(-4, .1).aim(1, 0), Ease.SMOOTH);

    // Tearing: wound, pulled apart, knocked back.

    /** Tearing a breach: wound in behind both hands, then pulled apart and knocked back a step by what opens. */
    private static final Beats OPEN = Beats
            .from(BodyPose.torso(10, -14, -4).stand(1.5, -4, 1.5, 3).head(6, .2))
            .to(TORN, BodyPose.torso(-10, 0, 0).hips(0, -.5).stand(3, -4, 3, 3.5).head(-8, 0), Ease.SMOOTH);

    /** A lance through a tear: leaning in behind the arm, then knocked back with it still out, holding the edge. */
    private static final Beats LANCE = Beats
            .from(BodyPose.torso(6, -12, -2).stand(1.5, -5, 1.5, 4))
            .to(3, BodyPose.torso(14, 24, 4).hips(0, 1).stand(1, -6.5, 1, 5).aim(1, 0), Ease.SNAP)
            .to(PUSHED + 2, BodyPose.torso(-6, 12, 2).hips(0, -.8).stand(1.5, -7, 1.5, 4).aim(1, 0), Ease.SMOOTH)
            .hold(SETTLING)
            .to(SETTLED, READY, Ease.SMOOTH);

    /** Locking space: rising with both hands up as the cage is drawn, then dragged down as it collapses. */
    private static final Beats LOCK = Beats
            .from(BodyPose.torso(4, 0, 0).stand(2, -3.5, 2, 3))
            .to(PUSHED, BodyPose.torso(-10, 0, 0).lift(.6).stand(2, -3.5, 2, 3).head(-12, .2), Ease.SMOOTH)
            .hold(FALLING)
            .to(FALLEN, BodyPose.torso(30, 0, 0).hips(0, -.3).stand(3, -5, 3, 4.5).head(8, .3), Ease.SNAP)
            .hold(FALLEN + 4)
            .to(FALLEN + 9, BodyPose.torso(4, 0, 0).stand(2, -3.5, 2, 3), Ease.SMOOTH);

    /** Rift Fall: reaching up onto the toes into the sky's tear, then dragged down by it when the ring is full. */
    private static final Beats RIFT = Beats
            .from(BodyPose.torso(4, 0, 0).stand(1.5, -3, 1.5, 3))
            .to(RAISED, BodyPose.torso(-16, 0, 0).lift(1.4).stand(1.5, -3, 1.5, 3).head(-16, .3), Ease.SMOOTH)
            .hold(DRAGGING)
            .to(DRAGGED, BodyPose.torso(48, 0, 0).stand(3, -6, 3, 6).head(-10, .2), Ease.SNAP)
            .hold(DRAGGED + 3)
            .to(DRAGGED + 8, BodyPose.torso(6, 0, 0).stand(2, -4, 2, 3.5), Ease.SMOOTH);

    /**
     * The first tear: wound round the middle with one hand out, feeling for the frequency and trembling as it is found;
     * then both hands pull it apart, the hips twist open, and the body is knocked back with the lead arm still up on its
     * edge, and held.
     */
    private static final Beats AWAKEN = Beats
            .from(BodyPose.torso(10, -24, -6).hips(-.3, -.3).stand(2, -4.5, 2, 3.5).head(6, .2))
            .hold(AWAKENED)
            .to(AWAKENED + 2, BodyPose.torso(-14, 20, 4).hips(0, -1.2).stand(2.5, -7, 2.5, 4).head(-8, .1), Ease.SNAP);

    private VibeMotion() {}

    /** Trembling as the frequency fights back, faded in once the shape has settled. */
    private static BodyPose strained(BodyPose shape, float age, float from, double size) {
        return shape.sway(Beats.wave(age, 1.8F, size) * Beats.settled(age, from), 0, Beats.wave(age, 2.6F, size * .6) * Beats.settled(age, from), 0, 0);
    }

    /** The body for one of these gestures at an age in ticks. */
    public static BodyPose body(ArmPose pose, float age) {
        return switch (pose) {
            case VIBE_PALM -> PALM.at(age);
            case VIBE_CROSS -> CROSS.at(age);
            case VIBE_KICK -> KICK.at(age);
            case VIBE_GROUND -> GROUND.at(age);
            case VIBE_SIDESTEP -> SIDESTEP.at(age);
            case VIBE_HOP -> HOP.at(age);
            case VIBE_STEP -> STEP.at(age);
            case VIBE_READ -> READ.at(age);
            case VIBE_GUARD -> GUARD.at(age);
            // Leaning in against the blast, rocked a little by it.
            case VIBE_CHANNEL -> CHANNEL.at(age).sway(Beats.wave(age - 7, 26, 1) * Beats.settled(age, REACHED), 0, 0, 0, 0);
            case VIBE_OPEN -> OPEN.at(age);
            case VIBE_LANCE -> LANCE.at(age);
            case VIBE_LOCK -> LOCK.at(age);
            case VIBE_RIFT -> age < DRAGGING ? strained(RIFT.at(age), age, RAISED, .8) : RIFT.at(age);
            case VIBE_AWAKEN -> age < AWAKENED ? strained(AWAKEN.at(age), age, 0, .3 + 1.2 * Beats.between(age, 0, AWAKENED))
                    : AWAKEN.at(age);
            default -> BodyPose.NONE;
        };
    }
}
