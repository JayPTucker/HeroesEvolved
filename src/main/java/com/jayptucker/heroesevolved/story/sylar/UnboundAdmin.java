package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.time.OwnClock;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What holds Sylar ({@link Unbound}, {@code OwnClock}) in the admin console: how each one fighting now stands, and each answer of his by itself. */
public final class UnboundAdmin {
    public static final String[] STARTS = {"Step out (as if this player trapped him)", "Throw this player", "Stop him as a Super does"};

    private UnboundAdmin() {}

    /** Every one of him in a fight now, his copies left out. */
    private static List<SylarEntity> fighting() {
        List<SylarEntity> out = new ArrayList<>(Meddling.live());
        out.removeIf(s -> !s.isAlive() || s.copy() || s.ring() == null);
        return out;
    }
    public static boolean any() { return !fighting().isEmpty(); }

    public static String status() {
        List<SylarEntity> all = fighting();
        if (all.isEmpty()) return "He isn't fighting anyone. Start the duel, the Collection, the way back's second fight or the End first.";
        StringBuilder out = new StringBuilder();
        for (SylarEntity s : all) out.append(out.isEmpty() ? "" : "; ")
                .append(s.inheritance() ? "The End" : s.frozenCity() ? "Frozen city" : s.duel() != null ? "Duel" : "Collection")
                .append(": ").append(s.unbound().status()).append("; ").append(OwnClock.status(s));
        return out.append(".").toString();
    }

    /** {@code target}: whoever he takes for the one who did it. The nearest of him to them answers. */
    public static String start(ServerPlayer target, int variant) {
        String who = target.getName().getString();
        SylarEntity s = fighting().stream().filter(o -> o.level() == target.level()).min(Comparator.comparingDouble(o -> o.distanceToSqr(target))).orElse(null);
        if (s == null) return "He isn't fighting anyone in " + who + "'s world.";
        return switch (variant) {
            case 0 -> s.unbound().stepOut(target) ? "He stepped out, and leaves " + who + " alone for " + Unbound.SHUNS / 20 + " seconds if there is anyone else to fight."
                    : "There is nowhere clear for him to step out to.";
            case 1 -> {
                s.unbound().launch(target);
                yield s.unbound().flinging() ? "The ring is closing under " + who + ": off it in time, nothing happens to them." : who + " is too far from him, or watching.";
            }
            default -> OwnClock.pin(s) ? "He stands still for " + OwnClock.PIN / 20 + " seconds." : "A Super stopped him a moment ago: the next can't for " + (OwnClock.PIN + OwnClock.PIN_AGAIN) / 20 + " seconds after it.";
        };
    }

    /** Whatever holds him lets go, and everything is forgotten: who he leaves alone, what he is wary of. */
    public static String letGo() {
        for (SylarEntity s : fighting()) s.unbound().forget();
        OwnClock.clear();
        return "Nothing holds him, he is leaving nobody alone, and stopped time can catch him again.";
    }
}
