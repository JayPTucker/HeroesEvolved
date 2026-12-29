package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Whoever they've a gold thread to, and how long it lasts. Feel ties one; All Together, and most of what they do for a friend, runs down it. */
public final class Threads {
    /** How long one lasts, how far it stretches, and the most they can have. */
    public static final int LASTS = 600, MOST = 8;
    public static final double STRETCHES = 48;
    private static final int RESEND = 40;
    private record Thread(LivingEntity to, long until) {}
    private static final class Held { final ServerPlayer p; final Map<UUID, Thread> to = new HashMap<>(); Held(ServerPlayer p) { this.p = p; } }
    private static final Map<UUID, Held> HELD = new HashMap<>();
    private Threads() {}

    static void tie(ServerPlayer p, LivingEntity to) {
        Held held = HELD.computeIfAbsent(p.getUUID(), id -> new Held(p));
        if (held.p != p) { held = new Held(p); HELD.put(p.getUUID(), held); }
        if (held.to.size() >= MOST && !held.to.containsKey(to.getUUID())) return;
        held.to.put(to.getUUID(), new Thread(to, Glimpses.now(p) + LASTS));
        MimicMoves.show(p, Piece.MIMIC_THREAD, MimicMoves.chest(to), MimicMoves.chest(p), 1, p, to.getId());
    }
    /** Everybody they've a thread to who's still there, nearest first. */
    public static List<LivingEntity> of(ServerPlayer p) {
        Held held = HELD.get(p.getUUID());
        if (held == null || held.p != p) return List.of();
        long now = Glimpses.now(p);
        held.to.values().removeIf(t -> now > t.until || !t.to.isAlive() || t.to.isRemoved() || t.to.level() != p.level() || t.to.distanceToSqr(p) > STRETCHES * STRETCHES);
        List<LivingEntity> out = new ArrayList<>();
        for (Thread t : held.to.values()) out.add(t.to);
        out.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p)));
        return out;
    }
    static List<ServerPlayer> friends(ServerPlayer p) { List<ServerPlayer> out = new ArrayList<>(); for (LivingEntity t : of(p)) if (t instanceof ServerPlayer q && MimicMoves.friend(p, q)) out.add(q); return out; }
    public static boolean to(ServerPlayer p, LivingEntity t) { return of(p).contains(t); }

    static void tick(long now) {
        if (now % RESEND != 0) return;
        for (Held held : List.copyOf(HELD.values())) {
            if (held.p.isRemoved()) { HELD.remove(held.p.getUUID()); continue; }
            for (LivingEntity t : of(held.p)) MimicMoves.show(held.p, Piece.MIMIC_THREAD, MimicMoves.chest(t), MimicMoves.chest(held.p), 1, held.p, t.getId());
        }
    }
    static void forget(ServerPlayer p) { HELD.remove(p.getUUID()); }
    static void clear() { HELD.clear(); }
}
