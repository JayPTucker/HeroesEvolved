package com.jayptucker.heroesevolved.motion;

import java.util.ArrayList;
import java.util.List;

/**
 * A gesture's body as a beat sheet: a shape at each age in ticks, and how the body gets from one to the next. Build one
 * once, in a constant, and read it with {@link #at}. The first shape is the one the gesture opens with: coming into it
 * from whatever came before, and out of the last one, is blended for you ({@code client/BodyMotion}).
 *
 * <p>The static methods are the same timing for anything else that moves with the body, such as its arms.
 */
public final class Beats {
    /** How the body moves into a shape. */
    public enum Ease {
        /** Out of one shape and into the next: weight shifting, settling, sinking. */
        SMOOTH,
        /** Gathering speed and arriving at full tilt: a blow landing. */
        DRIVE,
        /** Nearly there at once, then slowing: a recoil, or something flung open. */
        SNAP
    }

    private record Beat(float age, BodyPose shape, Ease ease) {}

    private final List<Beat> beats = new ArrayList<>();

    private Beats(BodyPose first) { beats.add(new Beat(0, first, Ease.SMOOTH)); }

    /** The shape the gesture opens with. */
    public static Beats from(BodyPose first) { return new Beats(first); }

    /** Arrives at {@code shape} at {@code age} ticks, which must come after the last beat. */
    public Beats to(float age, BodyPose shape, Ease ease) {
        if (age <= beats.getLast().age) throw new IllegalArgumentException("Beat at " + age + " is not after " + beats.getLast().age);
        beats.add(new Beat(age, shape, ease));
        return this;
    }

    /** Keeps the last shape until {@code age}. */
    public Beats hold(float age) { return to(age, beats.getLast().shape, Ease.SMOOTH); }

    /** The body at an age. After the last beat it stays in that shape. */
    public BodyPose at(float age) {
        for (int i = 1; i < beats.size(); i++) {
            Beat to = beats.get(i);
            if (age >= to.age) continue;
            Beat from = beats.get(i - 1);
            return from.shape.to(to.shape, ease(to.ease, between(age, from.age, to.age)));
        }
        return beats.getLast().shape;
    }

    /** How far from {@code from} to {@code to} an age has got, from 0 to 1. */
    public static float between(float age, float from, float to) {
        return Math.clamp((age - from) / (to - from), 0F, 1F);
    }

    public static float ease(Ease ease, float k) {
        float rest = 1 - k;
        return switch (ease) {
            case SMOOTH -> k * k * (3 - 2 * k);
            case DRIVE -> k * k;
            case SNAP -> 1 - rest * rest * rest;
        };
    }

    /** {@link #between}, eased. */
    public static float move(float age, float from, float to, Ease ease) { return ease(ease, between(age, from, to)); }

    /** A slow wave through a held shape, once every {@code period} ticks, {@code size} either way. */
    public static double wave(float age, float period, double size) {
        return size * Math.sin(age * 2 * Math.PI / period);
    }

    /** Fades a wave in over four ticks once a shape has settled at {@code from}, so it never starts with a jump. */
    public static float settled(float age, float from) { return move(age, from, from + 4, Ease.SMOOTH); }

    /** A jolt that starts at full strength at {@code at}, and is gone after {@code length}; 0 before it. */
    public static float jolt(float age, float at, float length) {
        if (age < at) return 0;
        float rest = 1 - between(age, at, at + length);
        return rest * rest;
    }
}
