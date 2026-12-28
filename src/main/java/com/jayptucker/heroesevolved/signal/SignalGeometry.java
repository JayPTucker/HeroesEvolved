package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Every number of the Signalman and what stands in his hall (docs/the-nine-fourteen.md), read by the fight, the art and the tests. Times are in ticks, lengths in blocks. */
public final class SignalGeometry {
    private SignalGeometry() {}

    /** A hand counts as on a lever for this long after it last was; and how long the points take one pair of hands. */
    public static final int HAND = 8, POINTS_ALONE = 80;

    // ---- him
    public static final float HEALTH = 540, PART_TWO = .66F, PART_THREE = .33F;
    /** The Power Level the fight is made for. */
    public static final int BASELINE = 15;
    public static final float WIDE = 1.2F, TALL = 3.5F;
    /** What one blow and one second may take of him; what all that hung in the red may take in the second it lands; and what a blow counts for from a plain weapon, or from no player. */
    public static final float HIT_CAP = .06F, SECOND_CAP = .045F, HIT_FLOOR = 12, NON_PLAYER_CAP = 3, PLAIN = .7F, PIERCE = .3F, HEAVY_SHARE = .05F;
    public static final int OWED = 5;
    /** How much more both of those let through while the lamp is bare; for how long all that hung in the red is still landing; and how many blows can hang. */
    public static final float BARE = 1.5F;
    public static final int LANDS_FOR = 12, HUNG_MOST = 80;
    /** With his back to you, and with the lamp bare. */
    public static final float OPEN = 1.5F, DOUBLE = 2;
    public static final int IDLE = 200;
    public static final float IDLE_HEAL = .05F;
    /** How fast he walks, a part each; and in the red, when he is in a hurry. */
    public static final double[] WALKS = {.07, .09, .06};
    public static final double HURRIES = .3;
    /** Ticks a power that gets somebody out of the way is good for, before a blow lands. */
    public static final int DODGE = 8;

    // ---- what his arm says
    /** Straight out is red. Dropped is clear. Hanging it means nothing. (In radians, up from straight out.) */
    public static final double CLEAR_AT = -.95, HANGS_AT = -1.45;
    /** From when he moves the arm: red comes at the end of the one, clear at the end of the other. */
    public static final int GOES_UP = 10, GOES_DOWN = 6;
    /** How long it is red: in the first part, in the second when it is all of the hall, and between two changes of its halves, at first and later. */
    public static final int RED_ONE = 100, RED_TWO = 80, HALVES = 80, HALVES_SOON = 60;
    /** How long the arm stays at clear before it hangs again. */
    public static final int CLEAR = 34;
    /** How long it hangs and says nothing. */
    public static final int RESTS = 96;
    /** Whoever has Sunborn has their own light about them, this far, while there is this much of it left in them: it isn't red in that. */
    public static final double DAY = 4, DAY_LEFT = .15;
    /** How long until the same power can lock his arm or his feet again. */
    public static final int POWER_AGAIN = 400;
    /** More than this much of him landing in one second, and he is down for that long. */
    public static final float KNOCKED = .1F;
    public static final int DOWN = 100;

    // ---- your own steps
    /** An image every so many blocks; how fast they come home, how near one has to come, and what each does. */
    public static final double STEP = 2, HOME = 1.15, STEP_WIDE = .85;
    public static final float STEP_HURT = 3;
    public static final int STEPS_MOST = 24;
    /** What each does to him, if they are somebody's whose light was always late. */
    public static final float STEP_HIM = .006F;

    // ---- three taps
    public static final int TAP_LANDS = 14, TAP_ENDS = 26, FALLS = 4;
    public static final double TAP = 1.6, TAP_FROM = 1.95;
    public static final int[] TAPS = {2, 3, 5};
    public static final float TAP_HURT = 9;
    /** How many plain hits break one that hangs. */
    public static final int BREAKS = 3;
    /** What one does to him that goes in at one seam and comes out of another over his own head. */
    public static final float SENT_HOME = .03F;
    /** On the clear side of the hall there is nothing to hold it: it falls as soon as it has been seen. */
    public static final int WEIGHT_FALLS = 22;

    // ---- the 9:14 in his hall
    public static final int TRAIN_SINGS = 80;
    public static final float TRAIN_HURT = 15;
    /** What it takes off him, and how long he is down for it. */
    public static final float TRAIN_TAKES = .05F;
    public static final int HIT_BY_IT = 120;
    /** In the second part he is off the lines until this long before it clears. */
    public static final int STEPS_ACROSS = 16;
    /** What it costs somebody very heavy to stop a train, and how near its front they have to be. */
    public static final double STOPS_COST = 14, STOPS = 7;

    // ---- neck and knee
    public static final int ROUND_TELL = 26, ROUND = 24, OVER = 40;
    public static final double REACH = 4, NECK_AT = 1.62, KNEE_AT = .5, KNEE_CLEARS = .35;
    public static final float ROUND_HURT = 8;
    /** How far round he has gone {@code age} ticks into one of them, of a whole turn: once round to the right for the neck, and back for the knee. */
    public static double spin(SignalAct act, double age) {
        double k = smooth(0, 1, (age - ROUND_TELL) / ROUND);
        return switch (act) { case NECK -> Math.PI * 2 * k; case KNEE -> -(Math.PI * 2 + TOO_FAR) * k; case OVER -> -TOO_FAR * (1 - smooth(OVER - 14, OVER, age)); default -> 0; };
    }
    /** With nothing to stop him he goes on round by this much. */
    public static final double TOO_FAR = 2.4;

    // ---- fog signals
    public static final int CLIP = 16, CAPS = 3, CAP_FUSE = 20, CAP_LIVES = 420;
    public static final double CAP_NEAR = 1.7, CAP = 2, CAP_DROPS = 4;
    public static final float CAP_HURT = 4;

    // ---- changing over
    /** When the other arm is off the gantry, and when it is on him; and how long it takes him to get over losing it. */
    public static final int TAKES_IT = 34, SETS_IT = 57, TAKEN = 90, CRACKS = 76;

    // ---- it's going out
    public static final int DIPS = 8, DIP = 24, DIP_MORE = 2, STEADY = 96, HITS_COST = 6, LOCKED = 120;
    /** How much of the hall goes with each dip. */
    public static final double DIP_TAKES = 2;
    /** What it does to whoever is where it is going. */
    public static final float FALL_HURT = 4;

    // ---- get them off
    /** How long he can hold it by himself, and how much longer for each pair of hands; and how long it takes him to get it up again. */
    public static final int HOLDS = 400, HOLDS_MORE = 100, SLIPS = 50;
    public static final double UNDER = 1.9;
    /** How near a carriage somebody has to be to get one of them out of it: in at the door and out again is all one step. */
    public static final double REACHES_IN = 3.6;

    public static double smooth(double a, double b, double x) { double k = Mth.clamp((x - a) / (b - a), 0, 1); return k * k * (3 - 2 * k); }
    /** The seam between the two halves of the hall, in the blueprint's own cells. */
    public static final double SEAM = (TunnelGeometry.HALL + TunnelGeometry.FALL) / 2.;
    /** Where he stands in the middle of it when the hall is cut in two, and which way he looks: his right hand is west. */
    public static final Vec3 MIDDLE = new Vec3(SEAM, TunnelGeometry.FEET, TunnelGeometry.MZ - 3.4);
}
