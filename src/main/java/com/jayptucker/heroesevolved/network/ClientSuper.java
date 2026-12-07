package com.jayptucker.heroesevolved.network;

/**
 * The client's copy of its Super meter ({@link SuperMeterPayload}), for the HUD's eclipse gauge and the Build page.
 * Plain data, safe for a dedicated server to load.
 */
public final class ClientSuper {
    private static float charge, shown;
    private static String role = "", action = "";
    private static int rank = 1, casts;
    private static boolean running, known;
    /** Client ticks since the meter last became full (for the flare), and since a Super was cast. */
    private static int sinceFull = 1000, sinceCast = 1000;

    private ClientSuper() {}

    static void receive(SuperMeterPayload payload) {
        boolean wasFull = full();
        if (payload.running() && !running) sinceCast = 0;
        charge = Math.clamp(payload.charge(), 0, 100);
        role = payload.role();
        action = payload.action();
        rank = payload.rank();
        casts = payload.casts();
        running = payload.running();
        if (!known) { shown = charge; known = true; }
        if (full() && !wasFull) sinceFull = 0;
    }

    /** Eases what the gauge draws toward the real charge (a fill never jumps), once a client tick. */
    public static void tick() {
        shown += (charge - shown) * (charge < shown ? .35F : .18F);
        if (Math.abs(charge - shown) < .05F) shown = charge;
        if (sinceFull < 1000) sinceFull++;
        if (sinceCast < 1000) sinceCast++;
    }

    public static float charge() { return charge; }
    /** The charge the gauge draws, eased (0 to 100). */
    public static float shown() { return shown; }
    public static boolean full() { return charge >= 99.999F; }
    public static String role() { return role; }
    public static String action() { return action; }
    /** The Super Level, 1 to 5, or 0 before the Super opens. */
    public static int rank() { return rank; }
    public static int casts() { return casts; }
    /** What the next Super Level needs, or "" at the top: the server's own words ({@code SuperMeter.next}). */
    public static String next(int powerLevel) { return com.jayptucker.heroesevolved.combat.SuperMeter.next(rank, powerLevel, casts); }
    public static boolean running() { return running; }
    public static int sinceFull() { return sinceFull; }
    public static int sinceCast() { return sinceCast; }

    /** For previews: sets the meter as if the server had sent it. */
    public static void preview(float charge, String role, String action, int rank, boolean running) {
        preview(charge, role, action, rank, com.jayptucker.heroesevolved.combat.SuperMeter.LEVEL_CASTS[Math.clamp(rank, 0, 5)], running);
    }

    /** For previews: as above, with this many casts of the Ultimate. */
    public static void preview(float charge, String role, String action, int rank, int casts, boolean running) {
        receive(new SuperMeterPayload(charge, role, action, rank, casts, running));
        shown = ClientSuper.charge;
    }
}
