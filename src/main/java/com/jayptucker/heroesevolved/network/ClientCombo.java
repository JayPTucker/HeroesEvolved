package com.jayptucker.heroesevolved.network;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The client's copy of its combo state (no client classes, so the payloads can name it on a server): whether it can
 * combo, whether combos are on, PvP, the cooldown, the partners near it and the combo each would make, the windows
 * open around it, and the combo it is playing now (for the camera). Time here is counted in client ticks by
 * {@link #tick}, which {@code ComboClient} calls while the game runs, so a paused game pauses every countdown.
 */
public final class ClientCombo {
    /** A first press waiting for its answer: {@code starter} pressed on {@code target}; this player would make {@code combo}. */
    public record Window(int starter, int target, String combo, long until) {}

    private static final ComboStatePayload NONE = new ComboStatePayload(false, true, false, 0, 0, List.of(), List.of());
    private static ComboStatePayload state = NONE;
    private static long clock, readyAt = -1000;
    private static final Map<Integer, Window> WINDOWS = new LinkedHashMap<>();
    private static int runTarget = -1, runPartner = -1, runTicks;
    private static String runCombo = "";
    private static long runEndsAt = -1000;
    private static boolean runChanged;

    private ClientCombo() {}

    public static void set(ComboStatePayload payload) {
        state = payload;
        readyAt = clock + payload.cooldown();
    }

    public static ComboStatePayload state() { return state; }

    /** Ticks until this player can combo again. */
    public static int cooldownLeft() { return (int) Math.max(0, readyAt - clock); }

    /** The combo this player would make with the player of this entity id, or "" if none. */
    public static String comboWith(int partner) {
        int i = state.partners().indexOf(partner);
        return i < 0 || i >= state.combos().size() ? "" : state.combos().get(i);
    }

    /** One client tick of the game: every countdown moves on. */
    public static void tick() {
        clock++;
        WINDOWS.values().removeIf(w -> w.until < clock);
        // A combo whose end never arrived is forgotten, so the player is never left held in place.
        if (runTarget >= 0 && clock > runEndsAt) endRun();
    }

    static void window(ComboWindowPayload payload) {
        if (payload.ticks() <= 0) WINDOWS.remove(payload.starter());
        else WINDOWS.put(payload.starter(), new Window(payload.starter(), payload.target(), payload.combo(), clock + payload.ticks()));
    }

    /** The windows open now. */
    public static Collection<Window> windows() { return WINDOWS.values(); }

    /** Ticks left in a window. */
    public static int left(Window window) { return (int) Math.max(0, window.until() - clock); }

    static void run(ComboRunPayload payload) {
        boolean on = payload.ticks() > 0;
        runTarget = on ? payload.target() : -1;
        runPartner = on ? payload.partner() : -1;
        runTicks = payload.ticks();
        runCombo = on ? payload.combo() : "";
        runEndsAt = clock + payload.ticks() + 10;
        runChanged = true;
        if (on) WINDOWS.clear();
    }

    /** The foe of the combo playing now, or -1. */
    public static int runTarget() { return runTarget; }

    /** The partner in the combo playing now, or -1. */
    public static int runPartner() { return runPartner; }

    public static int runTicks() { return runTicks; }

    public static String runCombo() { return runCombo; }

    /** True once after each start or end, so the camera can react. */
    public static boolean takeChange() {
        boolean changed = runChanged;
        runChanged = false;
        return changed;
    }

    public static void endRun() {
        runTarget = -1;
        runPartner = -1;
        runTicks = 0;
        runCombo = "";
        runChanged = true;
    }

    public static void clear() {
        state = NONE;
        readyAt = -1000;
        clock = 0;
        WINDOWS.clear();
        endRun();
    }
}
