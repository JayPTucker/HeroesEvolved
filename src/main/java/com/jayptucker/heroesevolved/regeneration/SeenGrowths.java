package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.network.GrowthPayload;
import java.util.List;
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
 * What a client has been told each body near it has grown ({@link GrowthPayload}), and when, by the level's own clock. No client class in
 * it: a climb ({@link #climbs}) is asked on both sides.
 */
public final class SeenGrowths {
    public record Seen(int[] kinds, long[] opened, long[] grown) {
        public @Nullable Growth kind(int part) { return of(kinds[part] & 7); }
        public @Nullable Growth also(int part) { return of(kinds[part] >> 3 & 7); }
        public @Nullable Growth open(int part) { return of(kinds[part] >> 6 & 7); }
        private static Growth of(int code) { return code == 0 ? null : Growth.ALL[code - 1]; }
        public int count() { int n = 0; for (int i = 0; i < 5; i++) if (kind(i) != null) n++; return n; }
        public boolean has(Growth.Part part, Growth k) { return kind(part.ordinal()) == k || also(part.ordinal()) == k; }
    }
    private static final Map<Integer, Seen> SEEN = new ConcurrentHashMap<>();
    /** Every Scar is on: everything's on everything. Sent with the pool, so it's asked there ({@code ClientReserves}). */
    private SeenGrowths() {}

    public static void accept(GrowthPayload v, long now) {
        boolean any = false;
        long[] opened = new long[5], grown = new long[5];
        for (int i = 0; i < 5; i++) { any |= v.kinds()[i] != 0; opened[i] = now - v.opened()[i]; grown[i] = now - v.grown()[i]; }
        if (any) SEEN.put(v.entity(), new Seen(v.kinds(), opened, grown)); else SEEN.remove(v.entity());
    }
    public static @Nullable Seen of(int entity) { return SEEN.get(entity); }
    public static void clear() { SEEN.clear(); }

    /** Barbed arms go up a wall as if it were a ladder. */
    public static boolean climbs(LivingEntity body) {
        if (!(body instanceof Player p) || p.isSpectator() || p.onGround() && !p.horizontalCollision || !barbed(p)) return false;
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
    private static boolean barbed(Player p) {
        if (p instanceof ServerPlayer s) return s.getServer() != null && RegenMoves.mine(s) && RegenMoves.level(s) >= 6 && List.of(Growth.Part.RIGHT_ARM, Growth.Part.LEFT_ARM).stream().anyMatch(a -> Growths.GROWTHS.has(s, a, Growth.BARBS));
        if (!p.level().isClientSide) return false;
        Seen s = of(p.getId());
        return s != null && (s.kinds[0] & CLIMBS) != 0;
    }
    /** Set on the right arm's kinds when they can climb: their Level's the server's to know. */
    static final int CLIMBS = 1 << 9;
}
