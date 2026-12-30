package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.network.PartsPayload;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * What a client has been told each body near it has on ({@link PartsPayload}), and since when, by the level's own clock. A part that's gone
 * is kept until it's rolled back up the limb. No client class in it: a climb ({@link #climbs}) is asked on both sides.
 */
public final class SeenParts {
    /** One part: {@code since} it was grown, and {@code until} it's gone ({@link Long#MAX_VALUE}: it's staying). */
    public record Part(Slot slot, PartKind kind, ShapeshiftForm form, long since, long until, boolean kept) {
        /** How much of it's there. */
        public float there(double now) { return PartGeometry.there((float) (now - since), until == Long.MAX_VALUE ? 1000 : (float) (until - now)); }
        /** How far down the limb the plates are, coming or going: 0 or 1 when there aren't any. */
        public float rolling(double now) {
            float in = (float) (now - since) / 9, out = until == Long.MAX_VALUE ? 0 : (float) (now - until + PartGeometry.SHRINKS) / PartGeometry.SHRINKS;
            return in < 1 ? Math.max(0, in) : out > 0 && out < 1 ? 1 - out : 0;
        }
    }
    public static final class Seen {
        public final Part[] parts = new Part[Slot.ALL.length];
        public int flags, block = -1;
        /** When it was shut, the ground's colour was taken, they went down on all fours, and got small: and when each of those stopped. */
        public final long[] began = new long[10], ended = new long[10];
        public @Nullable Part part(Slot slot, double now) { Part p = parts[slot.ordinal()]; return p == null || now >= p.until ? null : p; }
        public boolean is(int flag) { return (flags & flag) != 0; }
        /** How far into a state they are, 0 to 1, over {@code ticks} each way. */
        public float into(int flag, double now, float ticks) {
            int i = Integer.numberOfTrailingZeros(flag);
            return (float) (is(flag) ? Math.clamp((now - began[i]) / ticks, 0, 1) : Math.clamp(1 - (now - ended[i]) / ticks, 0, 1));
        }
    }
    private static final Map<Integer, Seen> SEEN = new ConcurrentHashMap<>();
    private SeenParts() {}

    public static void accept(PartsPayload v, long now) {
        Seen s = SEEN.computeIfAbsent(v.entity(), id -> new Seen());
        for (int i = 0; i < s.began.length; i++) {
            boolean was = (s.flags >> i & 1) != 0, is = (v.flags() >> i & 1) != 0;
            if (is && !was) s.began[i] = now; else if (was && !is) s.ended[i] = now;
        }
        s.flags = v.flags();
        if (v.block() >= 0) s.block = v.block();
        Part[] told = new Part[Slot.ALL.length];
        for (PartsPayload.Seen p : v.parts()) told[p.slot()] = new Part(Slot.ALL[p.slot()], PartKind.ALL[p.kind()], p.form(), now - p.age(), p.left() < 0 ? Long.MAX_VALUE : now + p.left(), p.kept());
        for (int i = 0; i < told.length; i++) {
            // Gone, but it takes a moment to go.
            if (told[i] == null && s.parts[i] != null && s.parts[i].until > now + PartGeometry.SHRINKS) { Part o = s.parts[i]; s.parts[i] = new Part(o.slot, o.kind, o.form, o.since, now + PartGeometry.SHRINKS, false); }
            else if (told[i] != null) s.parts[i] = told[i];
        }
        if (v.flags() == 0 && v.parts().isEmpty() && java.util.Arrays.stream(s.parts).allMatch(p -> p == null || p.until <= now) && java.util.Arrays.stream(s.ended).allMatch(e -> now - e > 20)) SEEN.remove(v.entity());
    }
    public static @Nullable Seen of(int entity) { return SEEN.get(entity); }
    public static void clear() { SEEN.clear(); }

    /** A spider's legs go up a wall as if it were a ladder. */
    public static boolean climbs(LivingEntity body) {
        if (!(body instanceof Player p) || p.isSpectator() || p.onGround() && !p.horizontalCollision || !legs(p)) return false;
        return wall(p);
    }
    /** Whether there's a wall right up against them. */
    public static boolean wall(Player p) {
        for (int y = 0; y < 2; y++) {
            BlockPos in = BlockPos.containing(p.getX(), p.getY() + y * .9 + .05, p.getZ());
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos wall = in.relative(d);
                Level level = p.level();
                if (level.hasChunkAt(wall) && level.getBlockState(wall).isFaceSturdy(level, wall, d.getOpposite()) && p.getBoundingBox().inflate(.12, 0, .12).intersects(new net.minecraft.world.phys.AABB(wall))) return true;
            }
        }
        return false;
    }
    /** Whether cobwebs let them by. */
    public static boolean unstuck(LivingEntity body) { return body instanceof Player p && legs(p); }
    private static boolean legs(Player p) {
        if (p instanceof ServerPlayer s) return s.getServer() != null && Parts.PARTS.keeps(s, PartKind.CLIMBERS);
        if (!p.level().isClientSide) return false;
        Seen s = of(p.getId());
        Part legs = s == null ? null : s.part(Slot.LEGS, p.level().getGameTime());
        return legs != null && legs.kept && legs.kind == PartKind.CLIMBERS;
    }
}
