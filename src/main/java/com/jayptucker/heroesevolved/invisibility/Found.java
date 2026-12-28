package com.jayptucker.heroesevolved.invisibility;

import java.util.ArrayList;
import java.util.List;

/**
 * How much of a thing has been found: the one number Invisibility runs on, on everything it makes and on whoever made it. Nothing
 * can be broken while there's any of it left to find. It takes a blow whole and shows where it was; once all of it's been found the
 * next one breaks it; and left alone for {@link #QUIET} ticks it starts to be forgotten.
 */
public final class Found {
    /** Ticks untouched before it starts to be forgotten, and what's forgotten a tick after that, out of all of it. */
    public static final int QUIET = 60;
    public static final double FORGETS = .01;
    public static final int PATCHES = 8;

    /** Where it was hit, across and up from the middle, and how big a patch that left. */
    public record Patch(float across, float up, float size) {}

    public final float most;
    private double amount;
    private long touched = -1000;
    private final List<Patch> patches = new ArrayList<>();
    private boolean broken;
    /** It has shrugged off its first ({@code What Was That?}). */
    boolean shrugged;

    public Found(float most) { this.most = most; }

    /** How much, with what's been forgotten since taken off. */
    public double amount(long now) { return Math.max(0, amount - Math.max(0, now - touched - QUIET) * FORGETS * most); }
    /** 0 nobody knows, 1 all of it. */
    public double share(long now) { return Math.clamp(amount(now) / most, 0, 1); }
    public boolean clear(long now) { return amount(now) < .01; }
    /** All of it: the next one breaks it. */
    public boolean cracked(long now) { return amount(now) >= most - .01; }
    public boolean broken() { return broken; }
    public long touched() { return touched; }

    /**
     * A blow. It takes as much as there ever was of it and lets the rest through, which is what's returned. One that lands on it when
     * it's cracked breaks it.
     */
    public float blow(double hit, float across, float up, long now) {
        if (cracked(now)) { broken = true; return (float) Math.max(0, hit - most); }
        find(hit, across, up, now);
        return (float) Math.max(0, hit - most);
    }
    /** Something finds a bit of it without hitting it: rain, a hand, a nose. It never breaks it. */
    public void find(double by, float across, float up, long now) {
        if (by <= 0) return;
        double had = amount(now);
        if (had < .01) patches.clear();
        amount = Math.min(most, had + by);
        touched = now;
        float size = (float) Math.clamp(.22 + by / most * .9, .25, 1.1);
        // One that's nearly where another was only makes that one bigger.
        for (int i = 0; i < patches.size(); i++) {
            Patch p = patches.get(i);
            if (Math.hypot(p.across - across, p.up - up) > p.size * .6) continue;
            patches.set(i, new Patch(p.across, p.up, Math.min(1.4F, p.size + size * .3F)));
            return;
        }
        if (patches.size() >= PATCHES) patches.removeFirst();
        patches.add(new Patch(across, up, size));
    }
    /** All of it, at once. */
    public void all(long now) { find(most, 0, 0, now); amount = most; }
    /** As good as new. */
    public void forget() { amount = 0; patches.clear(); shrugged = false; }
    public List<Patch> patches(long now) { return clear(now) ? List.of() : List.copyOf(patches); }
}
