package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * What being fooled does to a body: having struck nothing it is off balance for a second and the next blow is a critical
 * one; with a snake on its arm it can't swing; flat on its face it can do nothing. Only marks and vanilla's own slowness:
 * a player is never held, and a boss only loses its footing.
 */
public final class Balance {
    private record Off(ServerPlayer p, long until) {}
    private static final Map<UUID, Off> OFF = new HashMap<>();
    private static final Map<UUID, Long> ARMS = new HashMap<>();

    private Balance() {}

    /** {@code t} struck a lie, or walked into one: it won't fall for that kind again soon, and it stumbles through where it was. */
    static void fooled(ServerPlayer p, LivingEntity t, Lie l) {
        if (!Casts.foe(p, t)) return;
        Belief.shut(p, t, l.shape.kind, Casts.boss(t) ? BOSS_ONCE : ONCE);
        Belief.Mind mind = Belief.mind(p, t);
        mind.fooled++;
        off(p, t, BALANCE);
        // It falls through the middle of where the lie was.
        Vec3 way = l.heart().subtract(t.position()).multiply(1, 0, 1);
        if (!(t instanceof ServerPlayer) && !Casts.boss(t)) StyleMotion.push(t, (way.lengthSqr() < .01 ? t.getLookAngle().multiply(1, 0, 1) : way.normalize()).scale(.34));
        GiveGround.settle(t);
        MirageNodes.fooled(l, t, mind);
    }

    static void off(ServerPlayer p, LivingEntity t, int ticks) {
        OFF.put(t.getUUID(), new Off(p, now(t) + ticks));
        if (t instanceof Mob && !Casts.boss(t)) Captives.hold(p, t, Captives.How.HELD, ticks);
        show(p, Piece.MIR_STUMBLE, t.position(), t.position().add(t.getLookAngle()), 1, t, ticks);
    }
    /** Whoever fooled {@code t}, while it is still off balance. */
    static ServerPlayer by(LivingEntity t) { Off o = OFF.get(t.getUUID()); return o != null && now(t) < o.until ? o.p : null; }
    /** One blow is all it is worth. */
    static void steady(LivingEntity t) { OFF.remove(t.getUUID()); }

    /** It can't swing until it has shaken it off. */
    static void arm(LivingEntity t, int ticks) { ARMS.put(t.getUUID(), now(t) + (Casts.boss(t) || t instanceof ServerPlayer ? ticks / 2 : ticks)); }
    static boolean armless(LivingEntity t) { Long until = ARMS.get(t.getUUID()); return until != null && now(t) < until; }
    static void freeArm(LivingEntity t) { ARMS.remove(t.getUUID()); }

    /** Down flat, arms over its head. */
    static void duck(ServerPlayer p, LivingEntity t, int ticks) {
        if (t instanceof ServerPlayer || Casts.boss(t)) return;
        Captives.hold(p, t, Captives.How.HELD, ticks);
        show(p, Piece.MIR_FLAT, t.position(), t.position().add(t.getLookAngle()), 1, t, ticks);
    }

    private static long now(LivingEntity t) { return t.level().getGameTime(); }
    static void sweep(long time) { OFF.values().removeIf(o -> time > o.until + 40); ARMS.values().removeIf(u -> time > u + 40); }
    static void clear() { OFF.clear(); ARMS.clear(); }
}
