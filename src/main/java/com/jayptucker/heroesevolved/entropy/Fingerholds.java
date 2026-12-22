package com.jayptucker.heroesevolved.entropy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Walls somebody's hands have sunk into: anyone can climb them while the holds last. Asked by {@code mixin/FingerholdsMixin}
 * on both sides, since a climb is the player's own movement; the client learns of them with their drawing
 * ({@code AgedBlocksPayload.Kind.HOLDS}). An integrated server shares this class, so the two are kept apart.
 */
public final class Fingerholds {
    private static final Map<Level, Map<BlockPos, Long>> SERVER = new HashMap<>(), CLIENT = new HashMap<>();

    private Fingerholds() {}

    private static Map<Level, Map<BlockPos, Long>> side(Level level) { return level.isClientSide ? CLIENT : SERVER; }

    public static void add(Level level, BlockPos pos, int ticks) { synchronized (side(level)) { side(level).computeIfAbsent(level, l -> new HashMap<>()).put(pos.immutable(), level.getGameTime() + ticks); } }

    public static boolean has(Level level, BlockPos pos) {
        Map<BlockPos, Long> holds = side(level).get(level);
        Long until = holds == null ? null : holds.get(pos);
        return until != null && level.getGameTime() < until;
    }

    /** Whether {@code body} is up against a wall with holds in it. */
    public static boolean at(LivingEntity body) {
        if (!(body instanceof Player p) || p.isSpectator() || side(body.level()).isEmpty()) return false;
        Map<BlockPos, Long> holds = side(body.level()).get(body.level());
        if (holds == null || holds.isEmpty()) return false;
        for (int y = 0; y < 2; y++) {
            BlockPos in = BlockPos.containing(body.getX(), body.getY() + y * .9 + .05, body.getZ());
            for (Direction d : Direction.Plane.HORIZONTAL) if (has(body.level(), in.relative(d)) && body.getBoundingBox().inflate(.12, 0, .12).intersects(new net.minecraft.world.phys.AABB(in.relative(d)))) return true;
        }
        return false;
    }

    public static void tick(Level level) {
        Map<BlockPos, Long> holds = side(level).get(level);
        if (holds != null) synchronized (side(level)) { holds.values().removeIf(until -> level.getGameTime() > until); if (holds.isEmpty()) side(level).remove(level); }
    }
    public static void clear(boolean client) { (client ? CLIENT : SERVER).clear(); }
}
