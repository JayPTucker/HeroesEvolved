package com.jayptucker.heroesevolved.network;

/** The local player's stolen power as the server last sent it ({@link AbsorptionPayload}); empty when none. */
public final class ClientAbsorption {
    private static AbsorptionPayload held = new AbsorptionPayload("", "");

    private ClientAbsorption() {}

    static void receive(AbsorptionPayload payload) { held = payload; }

    /** The held power's path, or empty. */
    public static String power() { return held.power(); }

    /** Whom it was taken from, or empty. */
    public static String from() { return held.from(); }

    /** Forgets it (leaving a world). */
    public static void clear() { held = new AbsorptionPayload("", ""); }
}
