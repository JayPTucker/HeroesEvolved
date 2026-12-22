package com.jayptucker.heroesevolved.entropy;

/**
 * The four places of a body an edge can take, in the order they are drawn and synced (their ordinals are the wire
 * format). {@link #hurt} is what one costs when it gives way, in half hearts at Level 1.
 */
public enum Place {
    HOLDS(4), HEAD(6), CHEST(10), LEGS(6);

    public static final Place[] ALL = values();
    public final double hurt;
    Place(double hurt) { this.hurt = hurt; }

    public int bit() { return 1 << ordinal(); }

    /** Which one a look lands on: {@code up} is how far up the body (0 the feet, 1 the crown), {@code out} how far out from its middle line in half widths. */
    public static Place at(double up, double out) {
        if (up > .8) return HEAD;
        if (up < .38) return LEGS;
        return Math.abs(out) > .72 ? HOLDS : CHEST;
    }

    /** What an edge takes next from here: through the chest, which everything hangs from. */
    static final Place[][] NEXT = {{CHEST, HEAD, LEGS}, {CHEST, HOLDS, LEGS}, {HOLDS, HEAD, LEGS}, {CHEST, HOLDS, HEAD}};
}
