package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * The slices of a Mirage that never quite line up: three at Level 1, nine at 30. Every lie they tell uses one, and that
 * slice of them slips back into place. One that comes true brings its shimmer home at once; one that is found out leaves
 * them short for eight seconds. The gauge is how many are out <em>and believed</em>: all of them, and the heat can start
 * ({@link Heatstroke}, this gauge's surge). What it costs is being Only Light, this gauge's "spent".
 */
public final class Shimmers extends Reserve {
    public static final Shimmers SHIMMERS = new Shimmers();

    /** One that is out in a lie ({@code left} below 0), or on its way home. */
    static final class Away { int left = -1; }
    private final Map<UUID, List<Away>> away = new HashMap<>();

    private Shimmers() { super(NewPowers.MIRAGE); }

    List<Away> out(ServerPlayer p) { return away.computeIfAbsent(p.getUUID(), id -> new ArrayList<>()); }

    @Override public double capacity(ServerPlayer p) { return shimmers(MirageService.level(p)); }
    @Override protected double income(ServerPlayer p, Pool pool) { return 0; }
    @Override protected int safeTicks(ServerPlayer p) { return HEAT; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return onlyLight(held); }
    @Override protected int flags(ServerPlayer p) { return MirageService.flags(p); }

    public int home(ServerPlayer p) { return Math.max(0, (int) capacity(p) - out(p).size()); }

    /** Takes one for a lie; null if none is home, or in the heat, when a lie costs nothing. */
    Away take(ServerPlayer p) {
        if (surging(p) || home(p) <= 0) return null;
        Away one = new Away();
        out(p).add(one);
        refresh(p);
        return one;
    }
    /** Its lie is over: home in {@code ticks} (0: at once). */
    void back(ServerPlayer p, Away one, int ticks) {
        if (one == null) return;
        if (ticks <= 0) { if (out(p).remove(one)) refresh(p); }
        else one.left = ticks;
    }
    /** The one that has been away longest since it was found out comes home now (Red-Handed). */
    public boolean fetch(ServerPlayer p) {
        Away last = null;
        for (Away one : out(p)) if (one.left >= 0 && (last == null || one.left > last.left)) last = one;
        if (last == null) return false;
        back(p, last, 0);
        MirageService.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .5F, 1.8F);
        return true;
    }
    /** {@code n} of them gone for as long as if they had been found out (too much of somebody else's Charge). */
    public void burn(ServerPlayer p, int n) { while (n-- > 0 && home(p) > 0) { Away one = new Away(); one.left = LOST; out(p).add(one); } refresh(p); }
    @Override public void fill(ServerPlayer p) { allHome(p); }
    void allHome(ServerPlayer p) { out(p).removeIf(one -> one.left >= 0); refresh(p); }

    void refresh(ServerPlayer p) {
        Pool pool = pool(p);
        pool.amount = home(p); pool.away = out(p).size();
        if (!pool.surging && !spent(p) && !pool.given) pool.glow = Math.clamp(Lies.believed(p) / capacity(p), 0, 1);
        sync(p, false);
    }

    void homeward(ServerPlayer p) {
        List<Away> out = out(p);
        double rate = PlayerTimeSlow.rate(p);
        boolean counts = rate >= 1 || p.level().getGameTime() % Math.max(1, Math.round(1 / Math.max(.05, rate))) == 0, came = false;
        if (counts) for (Away one : List.copyOf(out)) if (one.left > 0 && --one.left == 0) { out.remove(one); came = true; }
        if (came) MirageService.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .25F, 1.6F);
        refresh(p);
    }

    // ---- The heat

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { Heatstroke.started(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) { Heatstroke.tick(p, over); if (over >= HEAT_MOST) endSurge(p); }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) { Heatstroke.ended(p, held); }
    /** Somebody touched them: they are there again. */
    void touched(ServerPlayer p) { Pool pool = pool(p); pool.spentUntil = now(p); sync(p, true); }

    @Override public void forget(ServerPlayer p) { away.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { away.clear(); super.clear(); }
}
