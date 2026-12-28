package com.jayptucker.heroesevolved.motion;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Closes a fist on something that is drawn at a place of its own (a blade held in a foe's chest), whatever the body
 * under the arm is doing. Hand-set arm angles can't: the torso's lean carries the shoulders, and one arm's turn with
 * them, away from the grip. In the player model's own space ({@link BodyRig}: pixels, y down, -z ahead).
 */
public final class Grip {
    /** How far down the arm from its pivot the middle of the fist is, and how far a shoulder gives to reach the grip. */
    public static final float FIST = 8, GIVE = 2.5F;

    private Grip() {}

    /** An arm on the grip: its turn, its pivot, and how far (in pixels) its fist still is from where it should be. */
    public record Arm(Quaternionf turn, Vector3f at, float miss) {}

    /**
     * The arm from {@code shoulder} with the middle of its fist on {@code grip}, and the thing it holds, which runs along
     * {@code along}, passing straight through the fist from back to front. {@code centre} is how far across from its
     * pivot the arm's box is centred (-1 for a wide right arm, .5 for a slim left one).
     */
    public static Arm hold(Vector3f shoulder, Vector3f grip, Vector3f along, float centre) { return reach(shoulder, grip, along, centre, FIST, GIVE); }

    /** The same with whatever is {@code down} the arm from its pivot on {@code grip} (its end is 10 down), and a shoulder that gives {@code gives} at most. */
    public static Arm reach(Vector3f shoulder, Vector3f grip, Vector3f along, float centre, float down, float gives) {
        Vector3f fist = new Vector3f(centre, down, 0), way = new Vector3f(grip).sub(shoulder);
        float gap = way.length() - fist.length(), give = Math.max(-gives, Math.min(gives, gap));
        way.normalize();
        // The turn that takes the fist's way to the grip's, and the front of the arm (-z) as near to the blade's as it goes.
        Quaternionf turn = frame(way, along).mul(frame(new Vector3f(fist).normalize(), new Vector3f(0, 0, -1)).conjugate());
        Vector3f at = new Vector3f(way).mul(give).add(shoulder);
        return new Arm(turn, at, turn.transform(new Vector3f(fist)).add(at).distance(grip));
    }

    /** The frame whose first axis is {@code first} and whose second is as near {@code second} as it can be. */
    private static Quaternionf frame(Vector3f first, Vector3f second) {
        Vector3f across = new Vector3f(second).fma(-second.dot(first), first);
        if (across.lengthSquared() < 1e-6F) across.set(first.y, first.z, first.x).fma(-(first.y * first.x + first.z * first.y + first.x * first.z), first);
        across.normalize();
        return new Quaternionf().setFromNormalized(new Matrix3f(first, across, new Vector3f(first).cross(across)));
    }
}
