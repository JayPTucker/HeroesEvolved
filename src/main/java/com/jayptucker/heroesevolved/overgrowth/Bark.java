package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;

/**
 * Rings of bark up an Overgrowth's arms: four at Level 1 to ten at 30. Waiting costs nothing; hurrying a plant costs a
 * ring for each age. Picking something ripe gives one back, and otherwise they grow back by themselves, twice as fast
 * in sun or rain. The glow is three buds: one opens for each ripe plant picked with every ring on, and three are
 * <b>Gone Wild</b> ({@link Wild}).
 */
public final class Bark extends Reserve {
    public static final Bark BARK = new Bark();

    private Bark() { super(NewPowers.OVERGROWTH); }

    @Override protected boolean refills() { return true; }
    @Override public double capacity(ServerPlayer p) { return rings(NewPowers.level(p, NewPowers.OVERGROWTH)); }

    @Override protected double income(ServerPlayer p, Pool pool) {
        return Wild.wooden(p) ? 0 : 1.0 / RING_BACK * (p.level().canSeeSky(BlockPos.containing(p.getEyePosition())) && (p.level().isDay() || p.level().isRaining()) ? 2 : 1);
    }

    /** Takes a ring to hurry something along; false with bare arms. */
    boolean ring(ServerPlayer p) {
        if (surging(p)) return true;
        if (of(p) < 1 - 1e-6) return false;
        spend(p, 1);
        sync(p, true);
        return true;
    }

    /** One more bud opens: something ripe was picked with every ring on. */
    void bud(ServerPlayer p) {
        if (surging(p) || spent(p)) return;
        boolean was = ready(p);
        glow(p, 1.0 / BUDS + 1e-9);
        if (!was && ready(p)) OvergrowthService.say(p, "overgrowth.heroesevolved.three_buds");
    }

    /** Another power's help puts a ring back (Power Amplification); its harm strips them. */
    public void mended(ServerPlayer p) { give(p, 1, false); sync(p, true); }
    public void strain(ServerPlayer p, int n) { Pool pool = pool(p); pool.amount = Math.max(0, pool.amount - n); sync(p, true); }

    // ---- Gone Wild

    @Override protected int safeTicks(ServerPlayer p) { return WILD + (OvergrowthService.has(p, "heartwood") ? HEARTWOOD : 0); }
    @Override protected int spentTicks(ServerPlayer p, int held) { return held >= safeTicks(p) ? WOODEN + 60 : SPENT_LEAST; }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { Wild.start(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        Wild.grow(p, (int) (now(p) - pool.surgeAt), safeTicks(p));
        if (over > 0) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        if (p.isAlive()) { if (held >= safeTicks(p)) { pool.amount = 0; Wild.wood(p); } else Wild.sprung(p, held / (double) safeTicks(p)); }
        else Wild.stop(p);
    }

    @Override protected int flags(ServerPlayer p) { return OvergrowthService.flags(p); }
    @Override public void fill(ServerPlayer p) { pool(p).spentUntil = -1000; super.fill(p); }
}
