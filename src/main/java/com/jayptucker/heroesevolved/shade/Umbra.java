package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The shadows a Shade casts: two at Level 1, eight at 30. Each move takes one, and it slides home over the ground when it is
 * done, quickly where it is dark and slowly where it is light. A foe touched unseen, or a light covered, makes the last of
 * them swell; a full one can change places with its owner ({@link Turnabout}, this gauge's surge), and what that costs is
 * the shadow itself, which runs ({@link Runaway}).
 */
public final class Umbra extends Reserve {
    public static final Umbra UMBRA = new Umbra();
    /** What a move is worth with no shadow left to do it. */
    public static final double BARE = .6;

    /** One that has done its work and is on its way home, or ({@code out}) hasn't finished it. */
    static final class Away {
        Vec3 at;
        boolean out = true;
        int left;
        Away(Vec3 at) { this.at = at; }
    }
    private final Map<UUID, List<Away>> away = new HashMap<>();
    private final Map<UUID, Boolean> extra = new HashMap<>();

    private Umbra() { super(NewPowers.SHADE); }

    List<Away> out(ServerPlayer p) { return away.computeIfAbsent(p.getUUID(), id -> new ArrayList<>()); }

    @Override public double capacity(ServerPlayer p) { return ShadeGeometry.shadows(ShadeService.level(p)) + (extra.containsKey(p.getUUID()) ? 1 : 0); }
    @Override protected double income(ServerPlayer p, Pool pool) { return 0; }
    @Override protected int safeTicks(ServerPlayer p) { return ShadeGeometry.LISTENS + (ShadeService.has(p, "long_leash") ? ShadeGeometry.LONG_LEASH : 0); }
    /** Nothing while it still listens. After that five seconds, and one more for each second past it; on good terms it never leaves. */
    @Override protected int spentTicks(ServerPlayer p, int held) {
        return held <= safeTicks(p) || ShadeService.has(p, "on_good_terms") ? 0 : 100 + Math.clamp(held - safeTicks(p), 0, ShadeGeometry.RUNS_BY + 20);
    }
    @Override protected int flags(ServerPlayer p) { return ShadeService.flags(p); }
    @Override public double strength(ServerPlayer p) { return surging(p) ? 1.35 : 1; }

    public int home(ServerPlayer p) { return Math.max(0, (int) capacity(p) - out(p).size()); }

    /** Takes one for a move at {@code at}. Null if none is home, or none is needed (a surge). */
    Away take(ServerPlayer p, Vec3 at) {
        if (surging(p) || home(p) <= 0) return null;
        Away one = new Away(at);
        out(p).add(one);
        refresh(p);
        return one;
    }

    /** It has done what it was sent for, at {@code at}: it starts home. */
    void done(ServerPlayer p, Away one, Vec3 at) {
        if (one == null || !one.out) return;
        one.out = false; one.at = at;
        double far = Math.min(48, at.distanceTo(p.position()));
        int lit = 0, of = Math.clamp((int) (far / 2), 1, 8);
        for (int i = 0; i < of; i++) {
            Vec3 on = at.lerp(p.position(), (i + .5) / of);
            double g = Shadows.ground(p.level(), on.x, on.y, on.z, 2, 6);
            if (Shadows.lit(p.level(), new Vec3(on.x, Double.isNaN(g) ? on.y : g, on.z))) lit++;
        }
        double share = lit / (double) of;
        // Over dark it is quick; over light it has to be careful, and at noon it takes its time.
        one.left = (int) Math.clamp(18 + 26 * share + far * (1.1 + 3.4 * share), 18, 160);
        ShadeService.show(p, Piece.SHADE_HOME, at, p.position(), one.left / 40.0, p);
    }

    /** All of them, now. */
    void allHome(ServerPlayer p) { out(p).clear(); refresh(p); }
    /** One more than they had, until it is used up by a rest or a death. */
    void oneMore(ServerPlayer p) { extra.put(p.getUUID(), true); allHome(p); }
    boolean hasExtra(ServerPlayer p) { return extra.containsKey(p.getUUID()); }
    /** Something burnt {@code n} of them away: they have to come all the way home. */
    public void burn(ServerPlayer p, int n) {
        for (int i = 0; i < n && home(p) > 0; i++) { Away one = new Away(p.position()); one.out = false; one.left = 80; out(p).add(one); }
        refresh(p);
    }

    void refresh(ServerPlayer p) {
        Pool pool = pool(p);
        pool.amount = home(p); pool.away = out(p).size();
        sync(p, false);
    }

    void homeward(ServerPlayer p) {
        List<Away> out = out(p);
        if (out.isEmpty()) { Pool pool = pool(p); if (pool.amount != home(p)) refresh(p); return; }
        double rate = com.jayptucker.heroesevolved.time.PlayerTimeSlow.rate(p);
        boolean came = false;
        for (Away one : List.copyOf(out)) {
            if (one.out) { if (++one.left > 1400) out.remove(one); continue; }
            one.left -= rate >= 1 || p.level().getGameTime() % Math.max(1, Math.round(1 / Math.max(.05, rate))) == 0 ? 1 : 0;
            if (one.left <= 0) { out.remove(one); came = true; }
        }
        if (came) { refresh(p); ShadeService.sound(p, p.position(), SoundEvents.PHANTOM_FLAP, .12F, 1.7F); }
    }

    // ---- Turnabout: the surge

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { Turnabout.started(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        Turnabout.tick(p, over);
        if (over == 0 && pool.surgeAt + safeTicks(p) - now(p) == ShadeGeometry.RESTLESS) Turnabout.restless(p);
        if (ShadeService.has(p, "on_good_terms")) {
            // The clock stands still while they both keep to the dark, and it never runs: it lies down again.
            if (!Shadows.lit(p.level(), p.position())) { if (over == 0) pool.surgeAt++; }
            else if (over > 0) endSurge(p);
        } else if (over >= ShadeGeometry.RUNS_BY) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        Turnabout.ended(p);
        if (now(p) >= pool.spentUntil) { ShadeService.pose(p, ArmPose.SHADE_SIT_UP, 14); return; }
        allHome(p);
        Casts.start(new Runaway(p, (int) (pool.spentUntil - now(p))));
    }

    /** It has been caught, or came by itself. */
    void caught(ServerPlayer p) { Pool pool = pool(p); pool.spentUntil = now(p); sync(p, true); }

    @Override public void forget(ServerPlayer p) { away.remove(p.getUUID()); extra.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { away.clear(); extra.clear(); super.clear(); }
}
