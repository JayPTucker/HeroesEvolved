package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.server.level.ServerPlayer;

/**
 * The late images out on the road: Redshift's resource, and its only gauge. What is counted is the road itself
 * ({@link Run}); nothing here is spent or refilled. The glow is the Starbow gathering ahead of a runner who is flat out
 * with every image out, and its surge is Past Red, after which they are Left Behind until their light gets home.
 */
public final class LateImages extends Reserve {
    public static final LateImages IMAGES = new LateImages();

    private LateImages() { super(NewPowers.REDSHIFT); }

    @Override public double capacity(ServerPlayer p) { return RedshiftGeometry.images(NewPowers.level(p, NewPowers.REDSHIFT)); }

    @Override protected double income(ServerPlayer p, Pool pool) { count(p, pool); return 0; }
    private void count(ServerPlayer p, Pool pool) {
        pool.amount = Math.min(capacity(p), Run.out(p));
        pool.away = Arrival.coming(p);
    }

    @Override protected int safeTicks(ServerPlayer p) { return RedshiftGeometry.PAST_RED; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return RedshiftService.has(p, "nothing_faster") ? 0 : RedshiftGeometry.left(held); }
    @Override protected int flags(ServerPlayer p) { return RedshiftService.flags(p); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { PastRed.begin(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) { count(p, pool); PastRed.tick(p, over); }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) { PastRed.over(p, spentTicks(p, held)); }
    /** Nothing to pour in: they are given their feet instead, at top speed from the first step. */
    @Override public void fill(ServerPlayer p) { Run.quicken(p, 1); }
    /** Behind their own light for {@code ticks}, whatever they did to deserve it (a backlash). */
    public void leftBehind(ServerPlayer p, int ticks) {
        if (surging(p)) endSurge(p);
        Pool pool = pool(p);
        pool.spentUntil = Math.max(pool.spentUntil, now(p) + ticks);
        PastRed.over(p, ticks);
        sync(p, true);
    }
    /** Past red the light is no stronger, only further behind: there is more of it. */
    @Override public double strength(ServerPlayer p) { return 1; }
}
