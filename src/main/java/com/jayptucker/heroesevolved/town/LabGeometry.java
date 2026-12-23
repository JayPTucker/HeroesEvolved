package com.jayptucker.heroesevolved.town;

/**
 * Where things are in Guynorman's lab, in the cells of its drawing (tools/generate-town-buildings.py, {@code lab}; layer 1 is
 * where people stand), for the server ({@link FirstTown}, {@link Downstairs}) and what is drawn there
 * ({@code client/town/FirstTownClient}) alike. {@code FirstTownGameTests} holds the drawing to them.
 */
public final class LabGeometry {
    private LabGeometry() {}

    /** The lamp on top of the dome. */
    public static final int[] LAMP = {10, 17, 13};
    /** The map table, over the hatch nobody mentions; and the boards round it that show a light at night. */
    public static final int[] TABLE = {14, 1, 6};
    public static final int BOARDS_X0 = 13, BOARDS_X1 = 15, BOARDS_Z0 = 5, BOARDS_Z1 = 7;
    /** Where his cat sits, and the bit of floor it stares at. */
    public static final int[] CAT = {12, 1, 5}, STARED_AT = {13, 1, 6};
    /** Just inside the front door: where anyone who got below without being let in finds themselves. */
    public static final int[] HALL = {10, 1, 4};

    // The lamp's light, for the server's word on where it is and the client's drawing of it.

    /** Ticks it takes to go round once. */
    public static final int SWEEP = 240;
    /** It is lit from this time of day to that. */
    public static final int LIT_FROM = 12_600, LIT_TO = 23_400;
    /** How far its beam reaches, in blocks. */
    public static final double BEAM = 190;

    /** How bright it burns at {@code time} of the day, 0 to 1: it warms up at dusk and goes down at dawn. */
    public static float lit(long time) {
        long t = Math.floorMod(time, 24_000L);
        if (t < LIT_FROM || t > LIT_TO) return 0;
        return Math.min(1, Math.min(t - LIT_FROM, LIT_TO - t) / 300F);
    }

    /** Which way it points at {@code gameTime} and a part of a tick, in radians. */
    public static double angle(long gameTime, float partial) { return (Math.floorMod(gameTime, SWEEP) + partial) / SWEEP * Math.PI * 2; }
}
