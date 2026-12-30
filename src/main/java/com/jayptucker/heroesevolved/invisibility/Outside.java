package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Take It Outside: a blast that went off in a bubble of theirs is still in there, and the next Force Push throws it at somebody. */
final class Outside {
    static final int KEEPS = 100;
    private record Blast(ServerPlayer owner, Vec3 at, float radius, long until, int seed) {}
    private static final Map<UUID, Blast> KEPT = new HashMap<>();
    private Outside() {}

    static void keep(ServerPlayer p, Vec3 at, float radius) {
        if (!ForceMoves.has(p, InvisibilitySkills.OUTSIDE)) return;
        Blast b = new Blast(p, at, radius, ForceFieldService.now(p) + KEEPS, p.getRandom().nextInt(1 << 20));
        KEPT.put(p.getUUID(), b);
        ForceMoves.show(p, Piece.FORCE_KEPT, at, at, KEEPS / 20.0, null, b.seed);
        ForceMoves.say(p, "invisibility.heroesevolved.blast_kept");
    }
    static boolean kept(ServerPlayer p) { return KEPT.containsKey(p.getUUID()); }
    /** What it does where it lands. */
    static double worth(float radius) { return Math.min(18, 6 + 2 * radius); }

    static boolean go(ServerPlayer p) {
        Blast b = KEPT.remove(p.getUUID());
        if (b == null || b.at.distanceTo(p.position()) > 24) return false;
        Vec3 to = StyleReach.aim(p, ForceGeometry.PLATE);
        int ticks = Math.max(3, (int) Math.ceil(b.at.distanceTo(to) / 1.6));
        ForceMoves.pose(p, ArmPose.FORCE_THROW, 14);
        ForceMoves.show(p, Piece.FORCE_KEPT, b.at, to, -ticks / 20.0, null, b.seed);
        ForceMoves.sound(p, b.at, SoundEvents.WIND_CHARGE_THROW, 1, .6F);
        InvisibilityService.gives(p);
        Casts.start(new ForceMoves.Out(p) {
            @Override protected boolean tick() {
                Vec3 a = b.at.lerp(to, Math.min(1, (age - 1.0) / ticks)), z = b.at.lerp(to, Math.min(1, (double) age / ticks));
                boolean met = !level.getEntitiesOfClass(LivingEntity.class, new AABB(a, z).inflate(.8), t -> t != p && t.isAlive() && ForceFieldService.foe(p, t)).isEmpty();
                if (age < ticks && !met) return true;
                burst(p, z, b.radius);
                return false;
            }
        });
        return true;
    }
    private static void burst(ServerPlayer p, Vec3 at, float radius) {
        double reach = Math.clamp(radius, 2.5, 6);
        Set<LivingEntity> all = new HashSet<>(ForceMoves.foes(p, at, reach));
        for (LivingEntity t : all) {
            if (!com.jayptucker.heroesevolved.combat.StyleHits.exposed(p, at, ForceMoves.middle(t))) continue;
            ForceFieldService.hurt(p, t, (float) (worth(radius) * (1 - .4 * ForceMoves.middle(t).distanceTo(at) / (reach + 1))));
            if (!Casts.boss(t)) com.jayptucker.heroesevolved.combat.StyleHits.away(t, at, ForceMoves.forward(p), 1.1, .45);
        }
        ForceMoves.show(p, Piece.FORCE_GOES, at, at.add(0, 1, 0), reach, null);
        ForceMoves.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.1F);
        CameraShakePayload.sendAround(p.serverLevel(), at, 24, .5F, 9);
    }
    static void tick(long time) { if (!KEPT.isEmpty()) for (Blast b : List.copyOf(KEPT.values())) if (time >= b.until || b.owner.isRemoved()) KEPT.remove(b.owner.getUUID()); }
    static void forget(ServerPlayer p) { KEPT.remove(p.getUUID()); }
    static void clear() { KEPT.clear(); }

    /** Where a throw of theirs would get to. */
    static final class StyleReach {
        private StyleReach() {}
        static Vec3 aim(ServerPlayer p, double reach) {
            LivingEntity t = com.jayptucker.heroesevolved.combat.StyleHits.aimed(p, reach, .8);
            return t != null ? ForceMoves.middle(t) : com.jayptucker.heroesevolved.combat.StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), reach);
        }
    }
}
