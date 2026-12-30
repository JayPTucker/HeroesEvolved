package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Earth Shackle, six ways: the ground shuts on a leg and keeps it. In the air it is a tunnel, and on the run it is a wave. */
final class Shackles {
    /** Everyone one Chain Gang has hold of, by who they are. */
    private static final Map<UUID, Set<LivingEntity>> GANG = new HashMap<>();
    private static boolean sharing;

    private Shackles() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> DensityService.dive(p);
            case SPRINT -> Earthworks.surf(p, DensityService.tier(p));
            case SNEAK -> DensitySkills.listen(p);
            case DODGE -> { LivingEntity foe = GeoMoves.attacker(p, 10); yield foe != null && grab(p, foe, GeoGeometry.LEG); }
            default -> { LivingEntity foe = GeoMoves.aimed(p, GeoGeometry.SHACKLES); yield foe != null && grab(p, foe, GeoGeometry.KNEES); }
        };
    }

    private static boolean grab(ServerPlayer p, LivingEntity foe, int ticks) {
        BlockState ground = EarthGeometry.earthUnder(foe.level(), DensityService.surfaceOf(foe).add(0, .1, 0), GeoMoves.has(p, GeoNodes.METAL));
        if (ground == null && !DensityService.embedded(foe)) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        GeoMoves.pose(p, ArmPose.EARTH_CRUSH, 14);
        GeoMoves.sound(p, foe.position(), SoundEvents.ROOTED_DIRT_BREAK, 1, .5F);
        boolean soft = ground != null && EarthGeometry.Material.of(ground) == EarthGeometry.Material.MUD || HydroService.soaked(foe);
        int hold = ticks + (soft ? 20 : 0);
        Casts.start(new GeoMoves.Heave(p) {
            final List<LivingEntity> on = new ArrayList<>();
            @Override protected boolean tick() {
                if (age < 3) return foe.isAlive();
                if (age == 3) {
                    take(foe, GeoMoves.damage(p, 4));
                    if (GeoMoves.has(p, GeoNodes.CHAIN)) for (LivingEntity t : StyleHits.foes(p, foe.position(), 6).stream().filter(t -> t != foe).sorted(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(foe))).limit(2).toList()) take(t, GeoMoves.damage(p, 2));
                    if (on.size() > 1) { Set<LivingEntity> gang = new HashSet<>(on); for (LivingEntity t : on) GANG.put(t.getUUID(), gang); }
                    return !on.isEmpty() && ticks == GeoGeometry.KNEES;
                }
                if (age < Press.HOLD + 2) return true;
                if (!held(GeoMoves.Move.SHACKLE)) return false;
                // Down to the chin.
                for (LivingEntity t : on) if (DensityService.deeper(t, GeoGeometry.CHIN_DEPTH, GeoGeometry.CHIN)) {
                    Vec3 at = DensityService.surfaceOf(t);
                    StyleHits.hurt(p, t, GeoMoves.damage(p, 3));
                    GeoMoves.show(p, Piece.DENSITY_ENTOMB, at, at, t.getBbWidth() + .3, null, ground);
                    GeoMoves.sound(p, at, SoundEvents.DEEPSLATE_BREAK, 1, .4F);
                }
                GeoMoves.pose(p, ArmPose.DENSITY_CLOSE, 12);
                return false;
            }
            private void take(LivingEntity t, float damage) {
                StyleHits.hurt(p, t, damage);
                // Already in a hole: it closes in round them, and they stay.
                if (DensityService.embedded(t)) DensityService.extend(t, hold, hold);
                else if (!DensityService.embed(t, p, hold, false, GeoGeometry.KNEE_DEPTH)) return;
                on.add(t);
                Vec3 at = DensityService.surfaceOf(t);
                GeoMoves.show(p, Piece.EARTH_SHACKLE, at, p.position(), t.getBbWidth() + (soft ? EarthGeometry.MUD_HOLD * 10 : 0), t, ground);
                DensityService.bankEarth(p, 2);
            }
        });
        return true;
    }

    /** Chain Gang: a third of what one of them takes goes to the others. */
    static void share(ServerPlayer by, LivingEntity hurt, float amount) {
        Set<LivingEntity> gang = GANG.get(hurt.getUUID());
        if (gang == null || sharing) return;
        if (!DensityService.embedded(hurt)) { GANG.remove(hurt.getUUID()); return; }
        sharing = true;
        try {
            for (LivingEntity t : List.copyOf(gang)) if (t != hurt && t.isAlive() && DensityService.embedded(t)) StyleHits.hurt(t, by.damageSources().playerAttack(by), amount / 3);
        } finally { sharing = false; }
    }
    static void clear() { GANG.clear(); }
}
