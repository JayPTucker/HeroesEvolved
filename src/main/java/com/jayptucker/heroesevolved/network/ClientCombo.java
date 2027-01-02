package com.jayptucker.heroesevolved.network;

/**
 * The client's copy of its combo state (no client classes, so the payload can name it on a server): whether this player's power has a move
 * for two, whether they have it switched on, and the wait after one. Time here is counted in client ticks by {@link #tick}, which
 * {@code ComboClient} calls while the game runs, so a paused game pauses the countdown.
 */
public final class ClientCombo {
    private static final ComboStatePayload NONE = new ComboStatePayload(false, true, 0, 0);
    private static ComboStatePayload state = NONE;
    private static long clock, readyAt = -1000;

    private ClientCombo() {}

    public static void set(ComboStatePayload payload) {
        state = payload;
        readyAt = clock + payload.cooldown();
    }

    public static ComboStatePayload state() { return state; }

    /** Ticks until this player can play one again. */
    public static int cooldownLeft() { return (int) Math.max(0, readyAt - clock); }

    /** One client tick of the game: the countdown moves on. */
    public static void tick() { clock++; }

    public static void clear() {
        state = NONE;
        readyAt = -1000;
        clock = 0;
    }
}
