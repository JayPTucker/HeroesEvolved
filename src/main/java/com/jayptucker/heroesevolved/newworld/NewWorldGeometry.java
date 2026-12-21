package com.jayptucker.heroesevolved.newworld;

/**
 * The numbers of the crossing and its landfall (docs/the-new-world.md), shared by the server ({@link Crossing},
 * {@link Landfall}, {@link LandingSpots}) and the drawing ({@code client/newworld/LandfallClient},
 * {@code client/effects/setpiece/LandfallArt}), so the camera cuts to the ground as the server is about to strike it.
 */
public final class NewWorldGeometry {
    private NewWorldGeometry() {}

    // ------------------------------------------------------------------
    // Where everyone comes down
    // ------------------------------------------------------------------

    /** Each landing is this far from the nearest other, in blocks: one to two kilometres. */
    public static final int APART_LEAST = 1000, APART_MOST = 2000;
    /** A spot this close to someone else's landing is never chosen, even when nothing better is found. */
    public static final int NEVER_NEARER = 700;
    /** The first landing in a world is looked for within this far of the new world's middle. */
    public static final int FIRST_WITHIN = 600;
    /** Spots tried before settling for the best land found, then for anything. */
    public static final int TRIES = 96;

    // ------------------------------------------------------------------
    // The fall
    // ------------------------------------------------------------------

    /** You come out of the sky this high over where you land (never above the world's top less {@link #CEILING_GAP}). */
    public static final int FALL_FROM = 220;
    public static final int CEILING_GAP = 8;
    /** How fast you are thrown down as you come out of the sky, blocks a tick (then gravity takes you). */
    public static final double THROWN = 1.4;
    /** A fall that hasn't reached the ground in this long (chunks that never came, a ledge) lands where it is. */
    public static final int FALL_MOST = 30 * 20;
    /** The camera leaves you for the ground this high over the landing, and watches you strike from there. */
    public static final double STRIKE_SHOT = 42;
    /** The ground camera: this far out from the landing and this high over the ground there. */
    public static final double GROUND_SHOT_OUT = 15, GROUND_SHOT_UP = 2.4;
    /** It holds on the crater, you lying sprawled in it, this long after the strike. */
    public static final int AFTER = 46;
    /**
     * Then you lie there and come round in your own eyes ({@code client/DazeView}) for {@code DOWN} ticks: out cold for the
     * first {@code OUT_COLD}, trying twice to open your eyes; then slow blinks, the sky swimming out of focus, the head
     * wandering, and up. The server holds the body flat from the strike until then.
     */
    public static final int DOWN = 180, OUT_COLD = 50;
    /** Nothing hurts you through the fall and after the strike until you are on your feet (you can't defend yourself). */
    public static final int SAFE_AFTER = AFTER + DOWN;
    /** How much of a falling star's landing yours is ({@code meteor/MeteorGeometry}'s sizes times this). */
    public static final float STRIKE = 0.85F;

    // ------------------------------------------------------------------
    // After
    // ------------------------------------------------------------------

    /** The narrator's lines after the strike, ticks after it: you struck, what you lost, where you are. */
    public static final int SAID_STRUCK = 8, SAID_LOST = 70, SAID_WHERE = 150, SAID_DEBRIS = 230;
    /** Dazed after the strike: slowed this long (a while after you get up), weakened this long. */
    public static final int DAZED = SAFE_AFTER + 100, WEAK = SAFE_AFTER + 240;

    // ------------------------------------------------------------------
    // The End coming down with you
    // ------------------------------------------------------------------

    /** Pieces of the End's island that come down round each landing from the hole. */
    public static final int DEBRIS = 3;
    /** They land this far from you: near enough to see them strike, far enough to go looking. */
    public static final int DEBRIS_NEAR = 140, DEBRIS_FAR = 420;
    /** The first starts falling this long after you strike, the next ones this far apart, each falling for this long. */
    public static final int DEBRIS_FROM = 150, DEBRIS_GAP = 170, DEBRIS_FALL = 200;
    /** A piece of the End, as it lies in its crater: this wide, and this many Aerolite ores in it at least and at most. */
    public static final int CHUNK_RADIUS = 3, ORES_LEAST = 5, ORES_MOST = 9;
}
