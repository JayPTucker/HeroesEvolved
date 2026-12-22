package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The gauge: how much is held, out of how much there is room for. Nothing refills it; {@link Load} is what it counts. Its
 * surge is One More (every weight twice, and nothing slows you), its price is being Buckled ({@link OneMore}).
 */
public final class Weights extends Reserve {
    public static final Weights WEIGHTS = new Weights();
    /** Until when an amplifier's Overcharge gives them two places more. */
    private final Map<ServerPlayer, Long> stronger = new WeakHashMap<>();
    private Weights() { super(NewPowers.HEAVYWEIGHT); }

    @Override public double capacity(ServerPlayer p) {
        return HeavyweightGeometry.capacity(NewPowers.growth(NewPowers.level(p, NewPowers.HEAVYWEIGHT))) + (now(p) < stronger.getOrDefault(p, -1000L) ? 2 : 0);
    }
    /** Power Amplification's Overcharge: room for two more while it runs... */
    public void stronger(ServerPlayer p, int ticks) { stronger.put(p, now(p) + ticks); refresh(p); }
    /** ...and its backlash: all of it comes down on them. */
    public void buckle(ServerPlayer p, int ticks) {
        stronger.remove(p);
        if (!authorized(p) || surging(p)) return;
        pool(p).spentUntil = Math.max(pool(p).spentUntil, now(p) + ticks);
        OneMore.buckle(p, ticks, Load.weight(p));
        sync(p, true);
    }
    @Override protected double income(ServerPlayer p, Pool pool) { set(p, pool); return 0; }
    @Override protected int flags(ServerPlayer p) { return HeavyweightService.flags(p); }
    @Override protected int safeTicks(ServerPlayer p) { return HeavyweightService.has(p, "not_full_yet") ? 200 : 160; }
    @Override protected int spentTicks(ServerPlayer p, int held) {
        if (HeavyweightService.has(p, "shrug")) return 0;
        return HeavyweightGeometry.BUCKLED + Math.max(0, held - safeTicks(p)) / 20 * HeavyweightGeometry.BUCKLED_MORE;
    }
    /** Twice the weight is already in every number; nothing is added on top. */
    @Override public double strength(ServerPlayer p) { return 1; }

    /** Every place full (Not Full Yet: two may be empty). */
    @Override public boolean ready(ServerPlayer p) {
        return !surging(p) && !spent(p) && Load.lifted(p) >= capacity(p) - (HeavyweightService.has(p, "not_full_yet") ? 2 : 0) && Load.lifted(p) > 0;
    }
    private void set(ServerPlayer p, Pool pool) {
        pool.amount = Math.min(capacity(p), Load.lifted(p));
        pool.away = Load.weight(p);
        if (!pool.surging) pool.glow = ready(p) ? 1 : 0;
    }
    /** What is held changed: told at once, so the ring and the chalk never lag the hands. */
    void refresh(ServerPlayer p) { if (authorized(p)) { set(p, pool(p)); sync(p, false); } }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { Load.peak(p, true); OneMore.started(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        pool.amount = Math.min(capacity(p), Load.lifted(p)); pool.away = Load.weight(p);
        OneMore.tick(p, over);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) { OneMore.ended(p, held, Load.weight(p), pool); Load.peak(p, false); }
    /** A friend took a share of it: up that much sooner. */
    void lift(ServerPlayer p, long until) { pool(p).spentUntil = until; sync(p, true); }
}
