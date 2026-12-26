package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Ember Mine: two embers hidden in the ground, dark already. Any fire of theirs opens them, or any foot. */
final class Mines {
    static final int LASTS = 800, ARMS = 8, MOST = 2;

    private static final class Mine {
        final ServerPlayer owner; final ServerLevel level; final Vec3 at; final long since;
        int going = -1;
        Mine(ServerPlayer owner, Vec3 at) { this.owner = owner; this.level = owner.serverLevel(); this.at = at; this.since = level.getGameTime(); }
        int age() { return (int) (level.getGameTime() - since); }
    }
    private static final List<Mine> MINES = new ArrayList<>();

    private Mines() {}

    static boolean plant(ServerPlayer p) {
        Vec3 at = FlightService.ground(p.serverLevel(), Storms.aimed(p, 16).add(0, .3, 0), 0, 3);
        if (at == null || PyroService.quenching(p.serverLevel(), BlockPos.containing(at))) { PyroMoves.say(p, "pyro.heroesevolved.no_ground"); return false; }
        List<Mine> mine = MINES.stream().filter(m -> m.owner == p).toList();
        if (mine.size() >= MOST) MINES.remove(mine.getFirst());
        MINES.add(new Mine(p, at));
        PyroGeometry.showPrivate(p, Piece.PYRO_MINE_ARM, at, .6, PyroService.isBlue(p));
        PyroMoves.pose(p, ArmPose.PYRO_SNUFF, 16);
        PyroMoves.sound(p, at, SoundEvents.FIRE_EXTINGUISH, .4F, 1.3F);
        return true;
    }

    static int count(ServerPlayer p) { return (int) MINES.stream().filter(m -> m.owner == p).count(); }

    private static void warn(Mine m) {
        if (m.going >= 0 || m.age() < ARMS) return;
        m.going = 0;
        PyroMoves.show(m.owner, Piece.PYRO_MINE_WARN, m.at, m.at, 2.5, null);
        PyroMoves.sound(m.owner, m.at, SoundEvents.CREEPER_PRIMED, .55F, 1.5F);
    }
    static void touched(ServerPlayer owner, Vec3 at, double radius) {
        for (Mine m : MINES) if (m.owner == owner && m.level == owner.level() && m.at.distanceToSqr(at) < (radius + .8) * (radius + .8)) warn(m);
    }
    static void along(ServerPlayer owner, Vec3 from, Vec3 to) {
        for (Mine m : MINES) if (m.owner == owner && m.level == owner.level() && Jets.nearest(from, to, m.at.add(0, .3, 0)).distanceToSqr(m.at.add(0, .3, 0)) < 3) warn(m);
    }

    static void tick(MinecraftServer server) {
        for (Mine m : List.copyOf(MINES)) {
            if (!MINES.contains(m)) continue;
            if (m.age() > LASTS || !m.owner.isAlive() || m.owner.level() != m.level || !PyroMoves.mine(m.owner) || !PowerRules.canAct(m.owner) || !m.level.hasChunkAt(BlockPos.containing(m.at))) { MINES.remove(m); continue; }
            if (m.going >= 0) {
                if (++m.going < PyroGeometry.MINE_WARNING) continue;
                MINES.remove(m);
                double radius = 2.5 * Embers.confined(m.level, m.at.add(0, 1, 0));
                List<LivingEntity> near = StyleHits.foes(m.owner, m.at.add(0, .8, 0), radius);
                Embers.open(m.owner, near);
                Embers.blast(m.owner, m.at, radius, 8, PyroService.isBlue(m.owner), null);
                for (LivingEntity t : near) if (Embers.dark(t) == null) PyroService.kindle(m.owner, t, 4);
            } else if (m.age() >= ARMS) {
                if (StyleHits.foes(m.owner, m.at.add(0, .5, 0), 1.6).stream().anyMatch(t -> PyroService.visibleFrom(m.level, m.at, t))) warn(m);
                else if (m.age() % 40 == 0) PyroGeometry.showPrivate(m.owner, Piece.PYRO_MINE_ARM, m.at, .6, PyroService.isBlue(m.owner));
            }
        }
    }
    static void forget(ServerPlayer p) { MINES.removeIf(m -> m.owner == p); }
    static void clear() { MINES.clear(); }
}
