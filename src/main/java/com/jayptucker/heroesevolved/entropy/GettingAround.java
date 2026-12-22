package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Cell;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** How an Entropy gets about, outside the tree: Straight Through a wall at a run, and Fingerholds up one. */
final class GettingAround {
    private static final class Mover { Vec3 last; int run, air; long next; }
    private static final Map<UUID, Mover> MOVERS = new HashMap<>();
    /** How far ahead of a runner the wall starts to go, and how long it takes: old by the time they get there. */
    private static final double AHEAD = 2.5;
    private static final int GOES = 5;

    private GettingAround() {}

    static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) if (level.getGameTime() % 20 == 0) Fingerholds.tick(level);
        for (Reserve.Pool pool : Grey.GREY.pools()) {
            ServerPlayer p = pool.player;
            if (!p.isAlive() || p.isSpectator() || p.isPassenger() || !PowerRules.canAct(p)) { MOVERS.remove(p.getUUID()); continue; }
            Mover m = MOVERS.computeIfAbsent(p.getUUID(), id -> new Mover());
            Vec3 at = p.position(), went = m.last == null ? Vec3.ZERO : at.subtract(m.last);
            m.last = at;
            m.run = p.isSprinting() && went.horizontalDistance() > .12 ? m.run + 1 : 0;
            m.air = p.onGround() ? 0 : m.air + 1;
            if (m.run >= 6 && p.onGround()) through(p, m);
            if (EntropyService.level(p) >= 6) climb(p, m);
        }
    }

    /** Straight Through: at a run, straight at it. What people made only; Geokinesis has the ground. */
    private static void through(ServerPlayer p, Mover m) {
        long now = Reserve.now(p);
        if (now < m.next || Math.abs(p.getXRot()) > 40) return;
        int level = EntropyService.level(p);
        List<BlockPos> hole = Surfaces.hole(p, p.position(), StyleHits.level(p), AHEAD, level >= 14 ? 2 : 1, s -> Surfaces.made(s) && Surfaces.through(s) <= level);
        if (hole.isEmpty()) return;
        m.next = now + 12;
        if (!OverexertionService.drain(p, .35 * hole.size())) return;
        Vec3 from = p.getEyePosition().add(StyleHits.level(p).scale(.5)).subtract(0, .4, 0);
        Surfaces.crumble(p, from, hole, GOES, EntropyGeometry.WALL_BACK, Kind.FALL);
        EntropyService.pose(p, ArmPose.ENT_THROUGH, 12);
        EntropyService.show(p, com.jayptucker.heroesevolved.styles.Piece.ENT_PRINT, Vec3.atCenterOf(hole.getFirst()).subtract(StyleHits.level(p).scale(.52)), from, 1.2, null);
        com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY);
    }

    /** Fingerholds: hands sunk into a wall, a pair at a time as they go up it. */
    private static void climb(ServerPlayer p, Mover m) {
        boolean on = m.air > 2 && FightingStyles.handsFree(p) && !p.isFallFlying() && !p.isInWater() && !p.getAbilities().flying;
        boolean up = false;
        if (on) {
            Vec3 way = StyleHits.level(p);
            Direction d = Direction.getNearest(way.x, 0, way.z);
            BlockPos feet = BlockPos.containing(p.getX(), p.getY() + .05, p.getZ()), wall = feet.relative(d);
            double gap = switch (d) { case EAST -> wall.getX() - p.getBoundingBox().maxX; case WEST -> p.getBoundingBox().minX - wall.getX() - 1; case SOUTH -> wall.getZ() - p.getBoundingBox().maxZ; default -> p.getBoundingBox().minZ - wall.getZ() - 1; };
            if (gap < .12 && way.dot(Vec3.atLowerCornerOf(d.getNormal())) > .75) {
                List<Cell> fresh = new ArrayList<>();
                for (int y = 0; y <= 3; y++) {
                    BlockPos at = wall.above(y);
                    var state = p.serverLevel().getBlockState(at);
                    if (!state.isCollisionShapeFullBlock(p.level(), at) || !Surfaces.ages(p, p.serverLevel(), at)) { if (y < 2) continue; break; }
                    up |= y < 2;
                    if (Fingerholds.has(p.level(), at)) continue;
                    Fingerholds.add(p.level(), at, EntropyGeometry.WALL_BACK);
                    fresh.add(new Cell(at, y * 2, state));
                }
                if (!fresh.isEmpty()) {
                    AgedBlocksPayload.send(p.serverLevel(), new AgedBlocksPayload(Surfaces.id(), Kind.HOLDS, p.getEyePosition(), EntropyGeometry.WALL_BACK, fresh));
                    EntropyService.sound(p, p.getEyePosition(), SoundEvents.GRAVEL_HIT, .8F, .8F);
                    OverexertionService.drain(p, .5);
                }
            }
        }
        boolean climbing = up && p.onClimbable();
        if (climbing) { p.resetFallDistance(); if (p.tickCount % 10 == 0) EntropyService.pose(p, ArmPose.ENT_CLIMB, 14); }
        EntropyService.flag(p, EntropyService.CLIMBING, climbing);
    }

    static void forget(ServerPlayer p) { MOVERS.remove(p.getUUID()); }
    static void clear() { MOVERS.clear(); Fingerholds.clear(false); }
}
