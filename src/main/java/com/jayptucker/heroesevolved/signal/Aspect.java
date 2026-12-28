package com.jayptucker.heroesevolved.signal;

/**
 * What his arm says, and so what the hall is: at red nothing arrives, at clear all of it does. With both arms, each half of the hall has its own.
 */
public enum Aspect {
    /** Hanging: it means nothing, and the hall is a hall. */
    NONE,
    RED, CLEAR,
    /** Red west of the seam and clear east of it, and the other way about. */
    WEST, EAST;

    /** Whether it is red on that side of the seam. */
    public boolean red(boolean west) { return this == RED || this == (west ? WEST : EAST); }
    public boolean split() { return this == WEST || this == EAST; }
    public boolean any() { return this != NONE && this != CLEAR; }
    /** Where his right arm goes for it, and his left once that is one. He stands with his right to the west when the hall is cut in two. */
    double arm() { return switch (this) { case NONE -> SignalGeometry.HANGS_AT; case RED, WEST -> 0; case CLEAR, EAST -> SignalGeometry.CLEAR_AT; }; }
    double other() { return switch (this) { case NONE -> SignalGeometry.HANGS_AT; case RED, EAST -> 0; case CLEAR, WEST -> SignalGeometry.CLEAR_AT; }; }
}
