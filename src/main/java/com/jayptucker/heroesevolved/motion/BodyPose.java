package com.jayptucker.heroesevolved.motion;

/**
 * What a gesture does with the body under its arms, the same for left- and right-handed players: "main" is the side of
 * the main hand. Angles are in radians and lengths in model pixels (16 to a block, before the player's own scale). Build
 * one with {@link #torso} and the methods after it; everything left out stays as vanilla has it.
 *
 * @param fold      the torso bends forward at the waist (back when negative)
 * @param turn      the main shoulder comes forward, into a main-hand strike (back, winding up, when negative)
 * @param tilt      the torso tips toward the main side
 * @param side      the hips move toward the main side
 * @param rise      the whole body leaves the ground
 * @param ahead     the hips move forward
 * @param feet      how far the feet stand on the spots below (0 leaves the legs alone, 1 plants them)
 * @param mainOut   the main foot's spot, outward from where it stands at rest
 * @param mainAhead the main foot's spot, forward from where it stands at rest
 * @param offOut    the other foot's spot, outward
 * @param offAhead  the other foot's spot, forward
 * @param nod       the chin drops (lifts when negative), on top of where the player looks
 * @param follow    how much of the torso's turn the head takes: 0 keeps the eyes on the target
 * @param mainAim   1 when the main arm aims along the look, so the torso carries its shoulder but never turns its aim
 * @param offAim    the same for the other arm
 * @param cock      the head goes over toward the main shoulder, on its own: an ear to it, or a question
 */
public record BodyPose(float fold, float turn, float tilt, float side, float rise, float ahead,
                       float feet, float mainOut, float mainAhead, float offOut, float offAhead,
                       float nod, float follow, float mainAim, float offAim, float cock) {
    /** How many numbers {@link #values} holds. */
    public static final int SIZE = 16;
    public static final BodyPose NONE = new BodyPose(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    /** One whose head sits straight. */
    public BodyPose(float fold, float turn, float tilt, float side, float rise, float ahead, float feet, float mainOut, float mainAhead,
                    float offOut, float offAhead, float nod, float follow, float mainAim, float offAim) {
        this(fold, turn, tilt, side, rise, ahead, feet, mainOut, mainAhead, offOut, offAhead, nod, follow, mainAim, offAim, 0);
    }

    /** A torso folded forward, turned into the main hand and tipped toward it, in degrees. */
    public static BodyPose torso(double fold, double turn, double tilt) {
        return new BodyPose(rad(fold), rad(turn), rad(tilt), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Moves the hips toward the main side and forward, in pixels. How low they sit follows from {@link #feet}. */
    public BodyPose hips(double side, double ahead) {
        return new BodyPose(fold, turn, tilt, (float) side, rise, (float) ahead, feet, mainOut, mainAhead, offOut, offAhead,
                nod, follow, mainAim, offAim, cock);
    }

    /** Lifts the whole body off the ground, in pixels. */
    public BodyPose lift(double pixels) {
        return new BodyPose(fold, turn, tilt, side, (float) pixels, ahead, feet, mainOut, mainAhead, offOut, offAhead,
                nod, follow, mainAim, offAim, cock);
    }

    /**
     * Plants both feet, in pixels outward and forward from where each stands at rest. The legs have no knees, so the hips
     * come down by exactly what the stance needs ({@link BodyRig#drop}): to crouch, set the feet wider.
     */
    public BodyPose stand(double mainOut, double mainAhead, double offOut, double offAhead) {
        return new BodyPose(fold, turn, tilt, side, rise, ahead, 1, (float) mainOut, (float) mainAhead, (float) offOut,
                (float) offAhead, nod, follow, mainAim, offAim, cock);
    }

    /** Drops the chin by {@code nod} degrees, and gives the head {@code follow} (0 to 1) of the torso's turn. */
    public BodyPose head(double nod, double follow) {
        return new BodyPose(fold, turn, tilt, side, rise, ahead, feet, mainOut, mainAhead, offOut, offAhead,
                rad(nod), (float) follow, mainAim, offAim, cock);
    }

    /** Which arms aim along the look (1) rather than hang from the torso (0). */
    public BodyPose aim(double main, double off) {
        return new BodyPose(fold, turn, tilt, side, rise, ahead, feet, mainOut, mainAhead, offOut, offAhead,
                nod, follow, (float) main, (float) off, cock);
    }

    /** Puts the head over toward the main shoulder, in degrees (the other one when negative). Nothing below the neck moves for it. */
    public BodyPose cock(double degrees) {
        return new BodyPose(fold, turn, tilt, side, rise, ahead, feet, mainOut, mainAhead, offOut, offAhead,
                nod, follow, mainAim, offAim, rad(degrees));
    }

    /** The same with the main and off sides swapped: for a move made with the other hand. */
    public BodyPose mirrored() {
        return new BodyPose(fold, -turn, -tilt, -side, rise, ahead, feet, offOut, offAhead, mainOut, mainAhead,
                nod, follow, offAim, mainAim, -cock);
    }

    /** Adds a little movement to a held shape: fold, turn and tilt in degrees, and the hips in pixels. */
    public BodyPose sway(double fold, double turn, double tilt, double side, double ahead) {
        return new BodyPose(this.fold + rad(fold), this.turn + rad(turn), this.tilt + rad(tilt), this.side + (float) side, rise,
                this.ahead + (float) ahead, feet, mainOut, mainAhead, offOut, offAhead, nod, follow, mainAim, offAim, cock);
    }

    /**
     * The same on a crouching body. Vanilla already folds it and brings it lower, so it takes half the forward fold, the
     * stance and the hips' movement: worked out so a fist that reaches the ground standing still does, and goes no deeper.
     */
    public BodyPose crouched() {
        return new BodyPose(fold > 0 ? fold / 2 : fold, turn, tilt, side / 2, rise, ahead / 2, feet, mainOut / 2, mainAhead / 2,
                offOut / 2, offAhead / 2, nod, follow, mainAim, offAim, cock);
    }

    /** Part of the way from this pose to another, every number on its own. */
    public BodyPose to(BodyPose other, float k) {
        float[] a = values(), b = other.values();
        for (int i = 0; i < SIZE; i++) a[i] += (b[i] - a[i]) * k;
        return of(a);
    }

    /**
     * The pose for a body that can't hold its stance: moving, off the ground, riding or swimming. {@code still} is 1
     * standing and 0 when the legs belong to the movement; only what is above the waist is left then.
     */
    public BodyPose grounded(float still) {
        if (still >= 1) return this;
        return new BodyPose(fold, turn, tilt, side * still, rise * still, ahead * still, feet * still, mainOut, mainAhead,
                offOut, offAhead, nod, follow, mainAim, offAim, cock);
    }

    public boolean none() {
        return fold == 0 && turn == 0 && tilt == 0 && side == 0 && rise == 0 && ahead == 0 && feet == 0 && nod == 0 && cock == 0;
    }

    public float[] values() {
        return new float[]{fold, turn, tilt, side, rise, ahead, feet, mainOut, mainAhead, offOut, offAhead, nod, follow, mainAim, offAim, cock};
    }

    public static BodyPose of(float[] v) {
        return new BodyPose(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11], v[12], v[13], v[14], v[15]);
    }

    private static float rad(double degrees) { return (float) Math.toRadians(degrees); }
}
