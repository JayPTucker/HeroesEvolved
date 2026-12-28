package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What the field has marked or left lying: magnetized foes, Lodes on the ground, and the iron it feels round each wielder. */
public final class AuroraField {
    /** Ticks a foe struck by a Lode stays magnetized (the Magnetize node). */
    public static final int MAGNETIZED = 120;

    private record Mark(LivingEntity body, UUID by, long until) {}
    private record Fallen(ServerPlayer owner, Vec3 at, int lodes, long until) {}
    private record Near(double iron, long at) {}

    private static final Map<UUID, Mark> MAGNETIZED_BODIES = new HashMap<>();
    private static final List<Fallen> FALLEN = new ArrayList<>();
    private static final Map<UUID, Near> NEAR = new HashMap<>();

    private AuroraField() {}

    public static boolean magnetized(LivingEntity t) {
        Mark m = MAGNETIZED_BODIES.get(t.getUUID());
        return m != null && m.body == t && t.level().getGameTime() < m.until;
    }

    /** Whose Lode it was that magnetized {@code t}, if they are about; or null. */
    public static @org.jetbrains.annotations.Nullable ServerPlayer magnetizer(LivingEntity t) {
        Mark m = MAGNETIZED_BODIES.get(t.getUUID());
        return m != null && magnetized(t) && t.level().getPlayerByUUID(m.by) instanceof ServerPlayer p ? p : null;
    }

    public static void magnetize(ServerPlayer p, LivingEntity t) {
        if (!SkillTreeService.has(p, "aurora_magnetize")) return;
        if (!magnetized(t)) SetPiecePayload.send(p.serverLevel(), Piece.AURORA_MAGNETIZED, Casts.centre(t), t.position(), t.getBbHeight(), t);
        MAGNETIZED_BODIES.put(t.getUUID(), new Mark(t, p.getUUID(), t.level().getGameTime() + MAGNETIZED));
    }

    /** The nearest magnetized foe to a point, for iron thrown past it. */
    public static LivingEntity nearestMagnetized(ServerPlayer p, Vec3 at, double radius) {
        LivingEntity best = null;
        double least = radius * radius;
        for (Mark m : MAGNETIZED_BODIES.values()) {
            if (!m.body.isAlive() || m.body.level() != p.level() || !magnetized(m.body) || !Casts.foe(p, m.body)) continue;
            double d = Casts.centre(m.body).distanceToSqr(at);
            if (d < least) { least = d; best = m.body; }
        }
        return best;
    }

    /** Iron near a wielder, 0 to 1, felt once a second. */
    public static double ironNear(ServerPlayer p) {
        long now = Reserve.now(p);
        Near near = NEAR.get(p.getUUID());
        if (near == null || now - near.at >= 20) { near = new Near(Iron.around(p), now); NEAR.put(p.getUUID(), near); }
        return near.iron;
    }

    /** During a Storm: loose iron and armoured foes near drift in. */
    static void drift(ServerPlayer p, double radius) {
        Vec3 heart = p.position().add(0, 1, 0);
        for (Entity e : p.level().getEntities(p, new AABB(heart, heart).inflate(radius), e -> Iron.loose(e)
                || e instanceof LivingEntity t && Casts.foe(p, t) && Iron.armoured(t) && !Casts.boss(t))) {
            Vec3 to = heart.subtract(e.position());
            double d = to.length();
            if (d < 2 || d > radius) continue;
            double pull = e instanceof LivingEntity ? .09 : .16;
            e.setDeltaMovement(e.getDeltaMovement().add(to.scale(pull / d)));
            e.hurtMarked = true;
        }
    }

    /** Lodes left on the ground by a Demagnetised wielder. */
    static void dropped(ServerPlayer p, Vec3 at, int lodes) {
        if (lodes <= 0) return;
        FALLEN.add(new Fallen(p, at, lodes, Reserve.now(p) + 1200));
        SetPiecePayload.send(p.serverLevel(), Piece.AURORA_FALLEN, at, at.add(0, 1, 0), Math.min(20, lodes), null);
    }

    /** Pull lifts fallen Lodes within reach back up; returns how many. */
    static int lift(ServerPlayer p, double radius) {
        int up = 0;
        for (Fallen f : List.copyOf(FALLEN)) if (f.owner == p && f.at.distanceToSqr(p.position()) < radius * radius) {
            FALLEN.remove(f); up += f.lodes;
            Lodes.LODES.returned(p, f.lodes);
            SetPiecePayload.send(p.serverLevel(), Piece.AURORA_HOME, f.at, p.position(), Math.min(20, f.lodes), p);
        }
        return up;
    }

    /** Lit for the wielder's party: they show through walls, and take more from them (Polar Glow). */
    static void glow(ServerPlayer p, LivingEntity t, int ticks) {
        if (!SkillTreeService.has(p, "aurora_polar_glow")) return;
        t.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false, false), p);
        LIT.put(t.getUUID(), new Mark(t, p.getUUID(), t.level().getGameTime() + ticks));
    }
    private static final Map<UUID, Mark> LIT = new HashMap<>();
    /** Whoever lit {@code t}, if it still glows. */
    static UUID litBy(LivingEntity t) {
        Mark m = LIT.get(t.getUUID());
        return m != null && m.body == t && t.level().getGameTime() < m.until ? m.by : null;
    }

    static void tick(long now) {
        if (now % 40 != 0) return;
        MAGNETIZED_BODIES.values().removeIf(m -> !m.body.isAlive() || !magnetized(m.body));
        LIT.values().removeIf(m -> !m.body.isAlive() || m.body.level().getGameTime() >= m.until);
        FALLEN.removeIf(f -> now > f.until);
    }

    static void forget(ServerPlayer p) { FALLEN.removeIf(f -> f.owner == p); NEAR.remove(p.getUUID()); }
    static void clear() { FALLEN.clear(); NEAR.clear(); MAGNETIZED_BODIES.clear(); LIT.clear(); }

    static double damage(ServerPlayer p, double base) {
        return base * NewPowers.grown(NewPowers.level(p, NewPowers.AURORA)) * Lodes.LODES.strength(p);
    }
}
