package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Everything that comes out of them goes through here. A vent is worth 3, and one more for every fifteen Core there was when it was let
 * go, up to four and half their Level; it's read before the cost is paid. Whoever it lands on has a dose. A raised shield stops one,
 * unless it goes Straight Through.
 */
final class Vents {
    /** One vent: what it's worth, what it cost, and whether it's touched anybody. */
    static final class Vent {
        final ServerPlayer p; final double worth, core; final int cost;
        int paid; boolean touched;
        Vent(ServerPlayer p, double cost) {
            this.p = p; core = Core.in(p); worth = worth(p); this.cost = (int) Math.round(cost);
            paid = Core.pay(p, cost);
        }
        double hot() { return core / Core.MOST; }
        /** Nobody was there. Half of it isn't wasted, with Safe Venting. */
        void close() { if (!touched && paid > 1 && has(p, RadiationSkills.SAFE_VENTING)) com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, paid / 2); }
    }
    interface Thrown { Vec3 by(LivingEntity t); }

    private Vents() {}

    static double worth(ServerPlayer p) { return RadiationGeometry.worth(Core.in(p), level(p)); }

    /** Lands it on all of them, for {@code share} of what it's worth and a dose {@code depth} deep. How many it reached. */
    static int land(Vent v, List<LivingEntity> foes, double share, int depth, Thrown thrown) {
        ServerPlayer p = v.p;
        if (foes.isEmpty()) return 0;
        v.touched = true;
        // Searing Palms: a crowd in one of them lets out twice as much, and it's half as hard again.
        if (foes.size() >= 3 && has(p, RadiationSkills.SEARING_PALMS)) { v.paid += Core.pay(p, v.cost); share *= 1.5; }
        boolean straight = straight(v), chain = has(p, RadiationSkills.CHAIN_VENT);
        int n = 0;
        for (LivingEntity t : List.copyOf(foes)) {
            if (!t.isAlive()) continue;
            if (Core.counts(p, t)) Core.fought(p);
            if (t.isDamageSourceBlocked(p.damageSources().playerAttack(p))) {
                if (!straight) { sound(p, t.position(), SoundEvents.SHIELD_BLOCK, 1, .8F); continue; }
                t.stopUsingItem();
            }
            if (chain && depth > 0 && RadiationSickness.depth(t) > 0) RadiationSickness.burst(t, p, v.worth * .35);
            hurt(p, t, v.worth * share * (RadiationSkills.soft(t) ? 1.25 : 1));
            if (t.isAlive()) {
                if (depth > 0 && RadiationSickness.give(t, p, depth) && depth >= RadiationSickness.DEEPEST) RadiationHidden.badIdea(p, t);
                Vec3 push = thrown == null ? null : thrown.by(t);
                if (push != null && !Casts.boss(t)) StyleHits.shove(t, push);
            }
            n++;
        }
        return n;
    }
    /** Straight into the body: it passes whatever they're wearing. */
    static void hurt(ServerPlayer p, LivingEntity t, double damage) {
        if (damage > 0) StyleHits.hurt(t, com.jayptucker.heroesevolved.ability.PowerDamage.of(p), (float) damage);
    }
    private static boolean straight(Vent v) { return v.core > Core.OVER && has(v.p, RadiationSkills.STRAIGHT); }

    // ---- Who's in the way of it
    /** Whether it gets from here to there: a wall stops it, unless it's hot enough to go through one block. */
    static boolean reaches(ServerPlayer p, Vec3 from, LivingEntity t) {
        Vec3 to = t.getBoundingBox().getCenter();
        if (StyleHits.exposed(p, from, to) || StyleHits.exposed(p, from, t.getEyePosition())) return true;
        return Core.before(p) > Core.OVER && has(p, RadiationSkills.STRAIGHT) && walls(p, from, to) <= 1;
    }
    /** How many solid blocks there are between two points. */
    private static int walls(ServerPlayer p, Vec3 from, Vec3 to) {
        Set<BlockPos> solid = new HashSet<>();
        int n = (int) Math.ceil(from.distanceTo(to) * 5);
        for (int i = 1; i < n; i++) {
            BlockPos at = BlockPos.containing(from.lerp(to, i / (double) n));
            if (!p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty()) solid.add(at);
        }
        return solid.size();
    }
    static List<LivingEntity> cone(ServerPlayer p, Vec3 from, Vec3 way, double reach, double cosine) {
        return foes(p, from, reach + 1).stream().filter(t -> {
            Vec3 to = t.getBoundingBox().getCenter().subtract(from);
            double far = to.length();
            return far <= reach + t.getBbWidth() / 2 && (far < 1.4 || to.normalize().dot(way) >= cosine) && reaches(p, from, t);
        }).toList();
    }
    static List<LivingEntity> round(ServerPlayer p, Vec3 at, double radius) {
        Vec3 from = at.add(0, .5, 0);
        return foes(p, at, radius).stream().filter(t -> reaches(p, from, t)).toList();
    }
    /** Everyone within {@code width} of a line, nearest first. */
    static List<LivingEntity> line(ServerPlayer p, Vec3 from, Vec3 to, double width) {
        Vec3 way = to.subtract(from);
        double long_ = way.length();
        if (long_ < 1e-3) return List.of();
        Vec3 d = way.scale(1 / long_);
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(width + 1), t -> StyleHits.hostile(p, t)).stream().filter(t -> {
            AABB box = t.getBoundingBox().inflate(width);
            return (box.contains(from) || box.clip(from, to).isPresent()) && reaches(p, from, t);
        }).sorted(java.util.Comparator.comparingDouble(t -> t.position().subtract(from).dot(d))).toList();
    }
    static Thrown outward(Vec3 at, double speed, double up) {
        return t -> { Vec3 out = t.position().subtract(at).multiply(1, 0, 1); return (out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize().scale(speed)).add(0, up, 0); };
    }
    static Thrown along(Vec3 way, double speed, double up) { Vec3 v = flat(way, 0).scale(speed).add(0, up, 0); return t -> v; }
}
