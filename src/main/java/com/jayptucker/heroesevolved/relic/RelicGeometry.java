package com.jayptucker.heroesevolved.relic;

/**
 * What a relic does for somebody whose power it isn't (docs/relics-and-dungeons.md): how far, how long and on which tick. Read by the server
 * ({@link RelicMoves}), the body ({@link RelicMotion}) and the drawing ({@code client/effects/setpiece/RelicArt}), so all three keep one schedule.
 */
public final class RelicGeometry {
    private RelicGeometry() {}

    // Hiro's hilt, Come Apart: it is turned in the belt behind them, and they are loose until a blow has gone through.
    /** The tick it turns over, how long they stay loose after it, and how long a blow is about going through (what else it does in that time goes through too). */
    public static final int APART_TURNED = 5, APART_LASTS = 200, APART_PASSES = 10;
    public static final int APART_EVERY = 2400;

    // The Ship's Compass, Follow the Needle: read off the palm, and then it goes, with them on it.
    /** The tick the needle settles and goes, and how long it pulls at most. */
    public static final int NEEDLE_SETTLES = 9, NEEDLE_MOST = 90;
    public static final int NEEDLE_EVERY = 2400;
    /** How far off a teammate may be, how near is near enough not to go, and how near it lets go (blocks); its top speed (blocks a tick). */
    public static final double NEEDLE_REACH = 64, NEEDLE_NEAR = 4, NEEDLE_LETS_GO = 2.4, NEEDLE_SPEED = 1.5;

    // The Lighthouse Lens, Flash: held up over the head, and its beam goes round once.
    /** Ticks: raised by, once round in, and brought down again in. */
    public static final int LAMP_RAISED = 9, LAMP_ROUND = 16, LAMP_LOWERED = 10, LAMP_TICKS = LAMP_RAISED + LAMP_ROUND + LAMP_LOWERED;
    public static final int LAMP_EVERY = 1800;
    /** How far it reaches and how high it is held (blocks); how long whoever it passes over is blind (ticks), and how long the dead burn (seconds). */
    public static final double LAMP_REACH = 12, LAMP_HIGH = 2.35;
    public static final int LAMP_BLIND = 100, LAMP_BURNS = 5;

    // The Red Signal Lamp, On Red: a rap on it at their hip, the other arm straight out, and what is near them all but stops.
    /** Ticks: rapped by (and the light goes out from it), how long it is red, how long the closing of it takes at the end of that, and what the body does for it. */
    public static final int RED_TAPPED = 6, RED_LASTS = 100, RED_TICKS = RED_TAPPED + RED_LASTS, RED_CLOSES = 12, RED_POSE = 30;
    public static final int RED_EVERY = 1800;
    /** How far it reaches (blocks), and what it leaves of anybody's time: one tick in so many (a boss is never under half: {@code redshift/SlowLight}). */
    public static final double RED_REACH = 10;
    public static final int RED_SLOWS = 6;

    /** How far round the beam has come at {@code age}, in radians from the way its bearer faced: none until it is up, once round and then still. */
    public static double turned(double age) {
        double k = Math.clamp((age - LAMP_RAISED) / LAMP_ROUND, 0, 1);
        return Math.PI * 2 * k * k * (3 - 2 * k);
    }
}
