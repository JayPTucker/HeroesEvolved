package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.story.prologue.LastDayFinale;
import com.jayptucker.heroesevolved.time.intro.VisionGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Sylar's theft (the user, December 19, 2026; docs/time-travel-plan.md, "The theft"): read off the Space-Time holder, he
 * folds back into the frozen moment at the street's mouth of the breach, steps through it, comes out of the hall's mouth,
 * lays a hand on Claire's shoulder where Noah holds her, and folds away with her. Its beats, where he stands at each and
 * the film's four shots, shared by the server ({@link WayBackTheft}) and the film (client/effects/intro/TheftFilm), so the
 * camera is on him at the tick he does it. Ticks count from the theft's start, the tick after his escape fold.
 */
public final class TheftGeometry {
    /** He folds in at the street's mouth, a step short of it, facing it. */
    public static final int ARRIVE = 12;
    /** He walks into the mouth from STEP to IN, and folds out of the street there. */
    public static final int STEP = 34, IN = 46;
    /** He folds out of the hall's mouth, and walks to her from WALK to THERE. */
    public static final int EMERGE = 60, WALK = 66, THERE = 88;
    /** His hand goes on her shoulder. */
    public static final int HAND = 100;
    /** Both fold away: the timeline changes here. */
    public static final int TAKE = 148;
    /** The whole frozen city lurches, a beat after. */
    public static final int LURCH = TAKE + 6;
    /** The film ends and Peter's scene begins (WayBackPeter). */
    public static final int END = 196;
    /** Where each shot starts: the street, the hall, close on the hand, wide on Noah's empty arms. */
    public static final int[] SHOTS = {0, 54, 84, 136};

    private TheftGeometry() {}

    private static LastDayFinale.Finale f() { return VisionGeometry.finale(); }

    /** Claire, held still at the moment the way back holds (WayBackMoment.STAB_HELD). */
    public static Vec3 claire() { return f().claire(WayBackMoment.STAB_HELD); }

    /** Noah, his arms round her. */
    public static Vec3 noah() { return f().noah(WayBackMoment.STAB_HELD); }

    /** Where he folds in on the street's side: a step and a half short of the mouth, on its north side. */
    public static Vec3 streetFrom() { return f().entry().add(0.35, 0, -1.7); }

    /** Where he folds out of the street: in the mouth's plane. */
    public static Vec3 streetIn() { return f().entry().add(0.1, 0, -0.15); }

    /** Where he comes out on the hall's side. */
    public static Vec3 hallOut() { return f().exit().add(0.1, 0, 0.45); }

    /** Where he stands with his hand on her: at her left shoulder, a little ahead of her, side-on to her. */
    public static Vec3 byClaire() { return f().thief(); }

    /** What he looks at there: straight across her, so his right palm meets her left shoulder. */
    public static Vec3 byClaireLook() { return f().thiefLook(); }

    /** What he looks at by her at {@code t}: her face as he gets there, turning square across her for his hand. */
    public static Vec3 turning(float t) {
        return lerp(claire().add(0, 1.4, 0), byClaireLook(), ease((t - THERE) / (HAND - THERE - 2)));
    }

    /** Where he is at tick {@code t} of the theft, or null while he is folded out of sight. */
    public static Vec3 sylar(float t) {
        if (t < ARRIVE || t >= TAKE || (t >= IN && t < EMERGE)) return null;
        if (t < IN) return lerp(streetFrom(), streetIn(), ease((t - STEP) / (IN - STEP)));
        return lerp(hallOut(), byClaire(), ease((t - WALK) / (THERE - WALK)));
    }

    /** Whether he is on the street's side at {@code t} (and so seen there), not the hall's. */
    public static boolean onStreet(float t) { return t < IN; }

    /** The shot at {@code t}: where the camera is and what it looks at, or null once the film is over. */
    public static Vec3[] camera(float t) {
        if (t < 0 || t >= END) return null;
        Vec3 e = f().entry(), x = f().exit();
        if (t < SHOTS[1]) {
            // The street: the mouth from up the road on its west side (the east kerb is trees and a wall), a slow push in
            // as he folds out of the air in front of it and walks in, three-quarters from behind.
            float k = ease(t / SHOTS[1]);
            return new Vec3[] {lerp(e.add(-3.0, 2.0, -5.0), e.add(-2.4, 1.8, -4.1), k), e.add(0.2, 1.35, -0.8)};
        }
        if (t < SHOTS[2]) {
            // The hall, from its open east side: the mouth on the right as he steps out of it, Claire and Noah held in
            // front of it on the left (from the south, Noah's back stood between the camera and the mouth).
            float k = ease((t - SHOTS[1]) / (SHOTS[2] - SHOTS[1]));
            return new Vec3[] {lerp(x.add(4.8, 1.9, 3.0), x.add(4.3, 1.8, 2.6), k), x.add(0.6, 1.25, 1.3)};
        }
        Vec3 c = claire(), ahead = x.subtract(c).multiply(1, 0, 1).normalize(), across = new Vec3(-ahead.z, 0, ahead.x);
        if (t < SHOTS[3]) {
            // Close, from in front of her, a little to her left and above: her face and her arms reaching for the
            // breach on the left, Noah's face behind hers, him side-on on the right as he comes up and turns, and his arm
            // across the gap between them with his palm on her shoulder in the middle. The line to his hand passes above
            // her raised arm and inside his head. (From in front and to her right, her own raised left arm hid his hand;
            // from beside him, his head filled the frame.) The cut comes as he reaches her: in the hall's shot she would
            // hide him for his last steps.
            float k = ease((t - SHOTS[2]) / (SHOTS[3] - SHOTS[2]));
            Vec3 between = c.add(across.scale(-0.5)).add(ahead.scale(0.1)).add(0, 1.38, 0);
            Vec3 eye = c.add(ahead.scale(2.3 - 0.3 * k)).add(across.scale(-0.6 - 0.02 * k)).add(0, 2.1 - 0.1 * k, 0);
            return new Vec3[] {eye, between};
        }
        // Wide: both gone, and Noah holding nobody.
        float k = ease((t - SHOTS[3]) / (END - SHOTS[3]));
        Vec3 n = noah(), mid = c.add(byClaire()).scale(0.5);
        return new Vec3[] {lerp(x.add(3.9, 2.3, -0.6), x.add(3.3, 1.9, 0.3), k), lerp(mid.add(0, 1.2, 0), n.add(-0.2, 1.1, -0.3), k)};
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, float k) { return a.add(b.subtract(a).scale(k)); }

    private static float ease(float k) {
        k = Mth.clamp(k, 0, 1);
        return k * k * (3 - 2 * k);
    }
}
