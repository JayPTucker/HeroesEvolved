package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.endgame.GraspGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Shape;
import com.jayptucker.heroesevolved.story.actor.ActorMotion.Track;

import static com.jayptucker.heroesevolved.endgame.GraspGeometry.*;
import static com.jayptucker.heroesevolved.story.actor.ActorMotion.*;

/**
 * Sylar with all of them on their knees (docs/the-living-seal.md, "Everyone down"), on the actors' frames and
 * {@link GraspGeometry}'s beats. He has won, and he is in no hurry: the weight on one leg, a hand turned over as he talks,
 * his face going along theirs. Then one arm does all of it: back, flung out open at them, shut, and up. The other comes up
 * after it with one finger out, the way he has opened everyone he ever took anything from; and there is nobody at the end of it.
 *
 * <p>Read by {@code SylarRenderer} off the film's clock, like {@link RuptureMotion} after it.</p>
 */
public final class GraspMotion {
    private GraspMotion() {}

    private static final int GONE = GRASP + LastCutGeometry.BLINK_OUT;

    /** At his ease over them: the hips out over the right leg, the chin down at them. */
    private static Shape stands() {
        return new Shape().arms(.08F, 0, .14F, .12F, 0, -.17F).legs(-.02F, .07F, .16F, -.13F).knees(0, .2F)
                .body(BodyPose.torso(-4, 7, -3)).head(17, 0);
    }
    /** All of them on the end of one arm, high, the whole side of him under it. */
    private static Shape lifts() {
        return new Shape().arms(-2.12F, -.2F, .16F, .3F, .1F, -.34F).legs(-.24F, .1F, .3F, -.1F).knees(.1F, .16F)
                .body(BodyPose.torso(-8, -16, 4)).head(-10, 6);
    }

    private static final Track TRACK = new Track(stands())
            .to(SPEAKS - 5, stands(), Ease.SMOOTH)
            // "On your knees": the hand comes up from the elbow and turns over, as if it were nothing to do with him.
            .to(SPEAKS + 5, stands().arms(-.72F, -.32F, .3F, .1F, 0, -.17F).body(BodyPose.torso(3, -9, -3)).head(20, 0), Ease.DRIVE)
            .to(SPEAKS + 24, stands().arms(-.6F, -.2F, .42F, .1F, 0, -.18F).body(BodyPose.torso(1, -4, -3)).head(15, 0), Ease.SMOOTH)
            .to(FACES, stands().body(BodyPose.torso(-3, 10, -3)), Ease.SMOOTH)
            // Back and low, the shoulder going round with it.
            .to(RAISES + 6, new Shape().arms(.62F, .1F, .42F, -.28F, 0, -.2F).legs(.2F, .08F, -.3F, -.08F).knees(.24F, .3F)
                    .body(BodyPose.torso(9, 30, 0).hips(0, -1)).head(10, -16).drop(.03F), Ease.SMOOTH)
            // Flung out at all of them, open; and shut.
            .to(SHUT, new Shape().arms(-1.5F, -.16F, .06F, .5F, 0, -.42F).legs(-.42F, .08F, .42F, -.08F).knees(.24F, .1F)
                    .body(BodyPose.torso(15, -26, 0).hips(0, 1.8)).head(-4, 14).drop(.05F), Ease.SNAP)
            .to(HOIST - 1, new Shape().arms(-1.34F, -.12F, .06F, .56F, 0, -.44F).legs(-.42F, .08F, .42F, -.08F).knees(.3F, .1F)
                    .body(BodyPose.torso(17, -22, 0).hips(0, 1.4)).head(0, 12).drop(.055F), Ease.SMOOTH)
            // And up, from the legs.
            .to(HOIST + 7, lifts().arms(-2.4F, -.2F, .18F, .42F, 0, -.44F).body(BodyPose.torso(-15, -20, 5)).head(-20, 8), Ease.DRIVE)
            .to(UP + 4, lifts(), Ease.SMOOTH)
            .to(POINTS - 6, lifts().head(-4, -8), Ease.SMOOTH)
            // One finger, along the line of a brow.
            .to(POINTS + 6, lifts().arms(-2.0F, -.24F, .18F, -1.42F, .24F, 0).body(BodyPose.torso(-3, 4, 1)).head(-10, -4), Ease.SMOOTH)
            .to(GONE - 1, lifts().arms(-2.0F, -.24F, .18F, -1.5F, .02F, 0).body(BodyPose.torso(1, 8, 1)).head(-12, -2), Ease.SMOOTH)
            // Nobody there: the head comes off the line first, then the shoulders, and the arm is still up as he looks down.
            .to(GONE + 3, lifts().arms(-1.95F, -.2F, .2F, -1.2F, .12F, -.12F).body(BodyPose.torso(-7, -4, 2)).head(-4, 20), Ease.SNAP)
            .to(GRASP + LastCutGeometry.THRUST, lifts().arms(-1.7F, -.1F, .34F, -.7F, .1F, -.5F).body(BodyPose.torso(-13, -2, 0).hips(0, -1)).head(12, 0), Ease.SMOOTH);

    /** His whole body, {@code u} ticks after he brought them there. */
    public static float[] frame(float u) {
        Shape s = new Shape();
        System.arraycopy(TRACK.at(u), 0, s.v, 0, SIZE);
        // Breathing, slow; his face going along theirs while the lens does.
        s.add(BODY, rad(Beats.wave(u, 52, 1.3))).add(HEAD, rad(Beats.wave(u, 52, -.9)));
        float over = Beats.between(u, 4, SPEAKS) * (1 - Beats.between(u, RAISES - 6, RAISES + 2));
        s.add(HEAD + 1, (float) Beats.wave(u, 74, .3) * over).add(BODY + 1, rad(Beats.wave(u, 74, 4) * over));
        // The weight of all of them in the one arm.
        float holds = Beats.between(u, SHUT, SHUT + 3) * (1 - Beats.between(u, GONE, GONE + 5));
        s.add(RIGHT_ARM, (float) Beats.wave(u, 2.3F, .02) * holds + (float) Beats.wave(u, 37, .05) * holds).add(RIGHT_ARM + 1, (float) Beats.wave(u, 3.1F, .018) * holds)
                .add(BODY + 2, rad(Beats.wave(u, 41, 1.4) * holds));
        return s.v;
    }

    private static float rad(double degrees) { return (float) Math.toRadians(degrees); }
}
