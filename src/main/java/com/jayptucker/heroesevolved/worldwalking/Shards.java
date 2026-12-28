package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.item.RelicsWorn;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The pieces of Hiro's blade in the bearer: three at Level 1 to nine at 30. There is no other gauge. A shard out in the
 * world holds a seam open and is missing from the blade in the hand. One sent out again before it has rested cracks;
 * with every one cracked, the next cut <b>breaks</b> the bearer ({@link Shatter}), or, on purpose, is
 * <b>Shatterpoint</b> (this Reserve's surge). Synced as the Reserve is: {@code amount} the shards at home, {@code away}
 * a bit for each one out and, nine bits up, for each one cracked.
 */
public final class Shards extends Reserve {
    public static final Shards SHARDS = new Shards();
    /** What {@link #send} answers besides a shard: none is needed (Shatterpoint), or the bearer broke. */
    public static final int FREE = -1, BROKE = -2;
    public static final int REST = 60, MEND = 100, BROKEN = 200, MOST = 9;
    /** How many times as fast they mend while the hilt they came off is on them. */
    public static final int HILT_MENDS = 2;

    static final class Set {
        final boolean[] out = new boolean[MOST], cracked = new boolean[MOST];
        final long[] homeAt = new long[MOST];
        long mendAt = -1000, sentAt = -1000, unbrokenUntil = -1000;
        /** Extra ticks a foe struck down adds to Shatterpoint. */
        int longer;
        Set() { java.util.Arrays.fill(homeAt, -1000); }
    }

    private final Map<UUID, Set> sets = new HashMap<>();

    private Shards() { super(NewPowers.WORLDWALKING); }

    Set set(ServerPlayer p) { return sets.computeIfAbsent(p.getUUID(), id -> new Set()); }

    @Override public double capacity(ServerPlayer p) { return WorldwalkingGeometry.shards(NewPowers.level(p, NewPowers.WORLDWALKING)); }
    public int count(ServerPlayer p) { return (int) capacity(p); }

    public int home(ServerPlayer p) {
        Set s = set(p);
        int n = 0;
        for (int i = 0; i < count(p); i++) if (!s.out[i]) n++;
        return n;
    }
    public int cracked(ServerPlayer p) {
        Set s = set(p);
        int n = 0;
        for (int i = 0; i < count(p); i++) if (s.cracked[i]) n++;
        return n;
    }
    public boolean full(ServerPlayer p) { return home(p) == count(p); }

    /** Between skipped beats, Unbroken or a surge, nothing cracks. */
    boolean safe(ServerPlayer p) { return surging(p) || now(p) < set(p).unbrokenUntil || Heartbeat.safe(p); }
    public boolean unbroken(ServerPlayer p) { return now(p) < set(p).unbrokenUntil; }

    /** Takes a shard for a cut: its number, {@link #FREE}, or {@link #BROKE}. */
    int send(ServerPlayer p) {
        if (surging(p)) return FREE;
        Set s = set(p);
        int n = count(p), pick = -1;
        long now = now(p);
        if (cracked(p) >= n && !safe(p)) { Shatter.shatter(p, true); return BROKE; }
        for (int i = 0; i < n; i++) if (!s.out[i] && (pick < 0 || s.homeAt[i] < s.homeAt[pick])) pick = i;
        if (pick < 0) {
            // None left at home: the oldest seam gives its own back, and that is a strain.
            pick = Seams.recallOldest(p);
            if (pick < 0) pick = 0;
            crack(p, pick);
        } else if (now - s.homeAt[pick] < PlayerTimeSlow.stretch(p, REST)) crack(p, pick);
        s.out[pick] = true; s.sentAt = now; s.mendAt = now;
        refresh(p);
        return pick;
    }

    /** Cracks {@code which}, or the next whole one if it already is. */
    void crack(ServerPlayer p, int which) {
        if (safe(p)) return;
        Set s = set(p);
        int n = count(p);
        for (int k = 0; k < n; k++) {
            int i = Math.floorMod(which + k, n);
            if (s.cracked[i]) continue;
            s.cracked[i] = true; s.mendAt = now(p);
            WorldwalkingService.cracked(p, cracked(p), n);
            break;
        }
        refresh(p);
    }
    void crackAll(ServerPlayer p) { Set s = set(p); for (int i = 0; i < count(p); i++) s.cracked[i] = true; s.mendAt = now(p); refresh(p); }

    /** Closes one crack; false if there was none. */
    boolean mend(ServerPlayer p) {
        Set s = set(p);
        for (int i = count(p) - 1; i >= 0; i--) if (s.cracked[i]) {
            s.cracked[i] = false; s.mendAt = now(p);
            refresh(p);
            return true;
        }
        return false;
    }
    void mendAll(ServerPlayer p) { java.util.Arrays.fill(set(p).cracked, false); refresh(p); }

    /** Another power's help closes a crack (Power Amplification). */
    public void mended(ServerPlayer p) { mend(p); }
    /** Too much at once: {@code n} more of them crack. */
    public void strain(ServerPlayer p, int n) { for (int i = 0; i < n; i++) crack(p, i); }

    /** A shard is back in the body. */
    void home(ServerPlayer p, int shard) {
        if (shard < 0 || shard >= MOST) return;
        Set s = set(p);
        if (!s.out[shard]) return;
        s.out[shard] = false; s.homeAt[shard] = now(p);
        refresh(p);
    }
    void allHome(ServerPlayer p) {
        Set s = set(p);
        for (int i = 0; i < MOST; i++) if (s.out[i]) { s.out[i] = false; s.homeAt[i] = now(p); }
        refresh(p);
    }
    void allOut(ServerPlayer p) { Set s = set(p); for (int i = 0; i < count(p); i++) s.out[i] = true; refresh(p); }

    /** How hard the blade cuts with what is left of it: seven tenths with none home, all of it with every one. */
    double edge(ServerPlayer p) { return surging(p) ? 1 : .7 + .3 * home(p) / count(p); }

    private void refresh(ServerPlayer p) {
        Pool pool = pool(p);
        Set s = set(p);
        int bits = 0;
        for (int i = 0; i < count(p); i++) { if (s.out[i]) bits |= 1 << i; if (s.cracked[i]) bits |= 1 << MOST + i; }
        pool.away = bits;
        pool.amount = home(p);
        // Every shard cracked is the full gauge: Shatterpoint is there to be taken.
        if (!pool.surging) pool.glow = cracked(p) / (double) count(p);
        sync(p, false);
    }

    @Override protected double income(ServerPlayer p, Pool pool) {
        Set s = set(p);
        long now = now(p);
        // Keeping them home mends them, one at a time.
        if (cracked(p) > 0 && !spent(p) && now - s.mendAt >= PlayerTimeSlow.stretch(p, (int) (MEND / WorldwalkingNodes.mending(p, full(p)) / (RelicsWorn.hilt(p) ? HILT_MENDS : 1)))) mend(p);
        refresh(p);
        return 0;
    }

    // ---- Shatterpoint

    @Override public boolean ready(ServerPlayer p) { return !surging(p) && !spent(p) && cracked(p) >= count(p); }
    @Override protected int safeTicks(ServerPlayer p) { return SAFE_TICKS + (WorldwalkingService.has(p, "breaking_point") ? 80 : 0) + set(p).longer; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return BROKEN; }
    void longer(ServerPlayer p, int ticks) { if (surging(p)) set(p).longer = Math.min(160, set(p).longer + ticks); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { set(p).longer = 0; allHome(p); WorldwalkingService.shatterpoint(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) { if (over > 0) endSurge(p); }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) { if (p.isAlive()) Shatter.shatter(p, false); }
    /** Broken: nothing can be cut until the pieces are back. */
    void broken(ServerPlayer p) { pool(p).spentUntil = now(p) + BROKEN; pool(p).surging = false; sync(p, true); }
    void whole(ServerPlayer p) { pool(p).spentUntil = -1000; allHome(p); mendAll(p); sync(p, true); }

    @Override protected int flags(ServerPlayer p) { return WorldwalkingService.flags(p); }

    @Override public void fill(ServerPlayer p) {
        Set s = set(p);
        java.util.Arrays.fill(s.out, false); java.util.Arrays.fill(s.cracked, false); java.util.Arrays.fill(s.homeAt, -1000);
        s.sentAt = -1000; s.unbrokenUntil = -1000;
        pool(p).spentUntil = -1000;
        refresh(p);
        super.fill(p);
    }

    @Override public void tick(MinecraftServer server) { super.tick(server); }
    @Override public void forget(ServerPlayer p) { sets.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { sets.clear(); super.clear(); }

    /** The middle of the sword arm's side of the chest: where the shards leave from and come home to. */
    static Vec3 heart(ServerPlayer p) { return p.position().add(0, p.getBbHeight() * .68, 0); }
}
