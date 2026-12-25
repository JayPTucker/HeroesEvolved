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

    /** In a world with no first town, each landing is this far from the nearest other, in blocks: one to two kilometres. */
    public static final int APART_LEAST = 1000, APART_MOST = 2000;
    /** A spot this close to someone else's landing is never chosen, even when nothing better is found. */
    public static final int NEVER_NEARER = 700;
    /**
     * The first landing in a world is looked for within this far of the new world's middle; a third of the way through the
     * looks with no open country found, twice as far, and then three times (a middle that is all jungle).
     */
    public static final int FIRST_WITHIN = 600;
    /**
     * In a world with a first town ({@code town/FirstTown}) everyone comes down close round it, this far from its bell, each
     * on a side of it nobody has come down on (the user, December 24, 2026: "It would be better if everyone landed near the
     * town where the quests are and the camera panned over to it properly"). A server sends a player the land ten chunks
     * round them if it is left as it comes: from here a place between the two has the crater and the town both
     * ({@code story/prologue/FilmChunks}), so the title's lens can fly from one to the other over real land.
     */
    public static final int TOWN_LEAST = 150, TOWN_MOST = 230;
    /** Never this close to one of its houses or streets, to the barn or the way there: a strike throws the ground forty blocks. */
    public static final int TOWN_CLEAR = 60;
    /** This far from everyone else who came down round it, if it can be; and never closer than that to them. */
    public static final int TOWN_APART = 110, TOWN_NEVER_NEARER = 64;
    /** Spots looked at before settling for the best land found, then for anything; one in this many is weighed whatever grows there. */
    public static final int LOOKS = 480, LOOKS_EACH = 10;
    /**
     * Nobody comes down within this many chunks of where a town is begun, or an outpost, if it can be helped: as far as one
     * reaches from there (a town eight, an outpost three or four), and forty blocks more for what a strike throws about.
     */
    public static final int CLEAR_OF_TOWNS = 11, CLEAR_OF_OUTPOSTS = 6;

    // ------------------------------------------------------------------
    // The fall
    // ------------------------------------------------------------------

    /** You come out of the sky this high over where you land , once the camera has left your own eyes. */
    public static final int FALL_FROM = 220;
    /**
     * First you open your eyes, falling (the user, December 21, 2026: "still in first person to hear the wind and see the
     * sunny sky as they fall"): this long in your own eyes before the camera leaves them. They open from
     * {@link #EYES_OPEN}, and you roll over from the sky to the land from {@link #EYES_TURN}. You fall slower meanwhile,
     * this many blocks a tick, from {@link #EYES_DROP} higher up, so the rest of the fall is what it was. Too near the
     * ground for it (a fall gone on with after leaving), the camera has the whole fall.
     */
    public static final int EYES = 156, EYES_OPEN = 34, EYES_TURN = 104;
    public static final double EYES_FALL = .8, EYES_DROP = EYES * EYES_FALL, EYES_LEAST = EYES_DROP + 70;
    /** How fast you are thrown down as you come out of the sky, blocks a tick (then gravity takes you). */
    public static final double THROWN = 1.4;
    /** A fall that hasn't reached the ground in this long (chunks that never came, a ledge) lands where it is. */
    public static final int FALL_MOST = 30 * 20;
    /** And that is counted from when they first move: until then their game is loading the new world, at most this long. */
    public static final int HANG_MOST = 60 * 20;
    /**
     * They have slipped a little by then: the throw reaches their game a tick before the hang does, which is a block and a
     * half. Counted as falling from that (it was, at one block), whoever took more than {@link #FALL_MOST} to load struck
     * the air they hung in.
     */
    public static final double HANG_SLIP = 4;
    /**
     * How high over the ground each thing you wear catches (boots, leggings, chest, helmet) and then what you carry: all
     * of it seen from outside, and over before the camera goes down to the ground ({@link #STRIKE_SHOT}).
     */
    public static final double[] BURN_AT = {186, 158, 130, 104, 80};
    /** Ticks from a worn piece catching until it is burnt through and comes off you. */
    public static final int BURN_GONE = 12;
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

    /** The day they fall into: the sun well up; between these hours the sky is left as it is, else it is made this one of the next morning. */
    public static final int MORNING = 2500, AFTERNOON = 9500, SUNNY = 3800;

    /** The day time (the save's clock) someone falling out of the sky at {@code day} sees: the same, or the next sunny morning. */
    public static long sunny(long day, boolean raining) {
        long hour = Math.floorMod(day, 24000L);
        if (!raining && hour >= MORNING && hour <= AFTERNOON) return day;
        return day - hour + (hour > SUNNY ? 24000 : 0) + SUNNY;
    }

    // ------------------------------------------------------------------
    // After
    // ------------------------------------------------------------------

    /** The narrator's lines after the strike, ticks after it: you struck, what you lost, where you are. */
    public static final int SAID_STRUCK = 8, SAID_LOST = 60, SAID_BURNT = 110, SAID_WHERE = 160, SAID_TOWN = SAFE_AFTER + 10, SAID_DEBRIS = 230;
    /** Dazed after the strike: slowed this long (a while after you get up), weakened this long. */
    public static final int DAZED = SAFE_AFTER + 100, WEAK = SAFE_AFTER + 240;

    // ------------------------------------------------------------------
    // The End coming down with you
    // ------------------------------------------------------------------

    /** Pieces of the End's island that come down round each landing from the hole. */
    public static final int DEBRIS = 3;
    /** They land this far from you: near enough to see them strike, far enough to go looking. */
    public static final int DEBRIS_NEAR = 140, DEBRIS_FAR = 420;
    /** And never this close to the first town, its barn or the way there, nor to where anyone else came down. */
    public static final int DEBRIS_CLEAR = 48;
    /** The first starts falling this long after you strike, the next ones this far apart, each falling for this long. */
    public static final int DEBRIS_FROM = 150, DEBRIS_GAP = 170, DEBRIS_FALL = 200;
    /** A piece of the End, as it lies in its crater: this wide, and this many Aerolite ores in it at least and at most. */
    public static final int CHUNK_RADIUS = 3, ORES_LEAST = 5, ORES_MOST = 9;
}
