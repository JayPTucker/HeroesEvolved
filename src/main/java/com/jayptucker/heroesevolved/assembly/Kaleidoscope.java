package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Kaleidoscope (it kept Faultline's node id): a ring of mirrors two high snaps shut round the foe they're looking at, open to the sky,
 * and it's held in the middle until the last one lands (a cell is never put where a body stands, so a foe left free walked out through
 * the gap). A blade of theirs that strikes a mirror is caught, and rattles about inside ({@link Shards}), harder every time.
 */
final class Kaleidoscope {
    /** Its mirrors, the floor of the space inside, who it was put round, when the last mirror lands, and when it falls. */
    record Ring(ServerLevel level, Set<BlockPos> cells, BlockPos middle, LivingEntity target, long closes, long until) {
        Vec3 floor() { return Vec3.atBottomCenterOf(middle); }
        /** The space inside, a little generous, so a foe pressed against the glass is still in it. */
        AABB inside() { return new AABB(middle).expandTowards(0, 1, 0).inflate(.25, 0, .25); }
    }
    private static final Map<UUID, Ring> RINGS = new HashMap<>();
    private Kaleidoscope() {}

    static boolean can(ServerPlayer p) {
        LivingEntity target = AssemblyMoves.aimed(p, 32);
        if (target == null) return AssemblyMoves.refuse(p, "assembly.heroesevolved.nobody");
        if (target.getBbWidth() > AssemblyGeometry.KALEIDO_WIDTH || target.getBbHeight() > AssemblyGeometry.KALEIDO_HEIGHT) return AssemblyMoves.refuse(p, "assembly.heroesevolved.too_big");
        if (Matter.of(p) < 8) return AssemblyMoves.refuse(p, "assembly.heroesevolved.no_matter");
        return Builds.buildable(p, p.serverLevel(), AssemblyGeometry.kaleidoscope(target.blockPosition()));
    }
    static boolean cast(ServerPlayer p) {
        LivingEntity target = AssemblyMoves.aimed(p, 32);
        if (target == null) return false;
        BlockPos center = target.blockPosition();
        List<BlockPos> shape = AssemblyGeometry.kaleidoscope(center);
        long now = p.serverLevel().getGameTime();
        Ring ring = new Ring(p.serverLevel(), new HashSet<>(shape), center, target, now + (long) Math.ceil(AssemblyGeometry.kaleidoArrival(shape.size())) + 1, now + AssemblyGeometry.KALEIDO_TICKS);
        // In the middle at once, so its body is clear of every mirror's cell before the first one lands.
        hold(ring);
        Builds.paced(p, shape, AssemblyGeometry.KALEIDO_TICKS, "kaleidoscope", AssemblyGeometry.KALEIDO_DELAY, AssemblyGeometry.KALEIDO_RATE);
        RINGS.put(p.getUUID(), ring);
        AssemblyMoves.show(p, Piece.MATTER_KALEIDO, ring.floor(), p.position(), 1, p);
        AssemblyMoves.pose(p, ArmPose.MATTER_KALEIDO, 14);
        AssemblyMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1.4F);
        AssemblyMoves.sound(p, ring.floor(), SoundEvents.GLASS_PLACE, 1, .8F);
        return true;
    }
    /** The ring of {@code p}'s that this cell's a mirror of. */
    static @Nullable Ring mirror(ServerPlayer p, ServerLevel level, BlockPos cell) {
        Ring k = RINGS.get(p.getUUID());
        return k != null && k.level == level && k.until > level.getGameTime() && k.cells.contains(cell) && AssemblyTerrain.get(level).owned(level, cell, p.getUUID()) ? k : null;
    }
    static void tick() {
        RINGS.values().removeIf(k -> k.until <= k.level.getGameTime());
        for (Ring k : RINGS.values()) if (k.level.getGameTime() <= k.closes) hold(k);
    }
    /** In the middle of the ring while it closes. Bosses never are (it still forms), and one that's been thrown well clear is let go. */
    private static void hold(Ring k) {
        LivingEntity foe = k.target;
        Vec3 floor = k.floor(), off = foe.position().subtract(floor);
        if (!foe.isAlive() || foe.isRemoved() || foe.level() != k.level || Casts.boss(foe) || off.horizontalDistanceSqr() > 2.25) return;
        if (off.horizontalDistanceSqr() > 1e-4) foe.teleportTo(floor.x, foe.getY(), floor.z);
        foe.setDeltaMovement(0, Math.min(0, foe.getDeltaMovement().y), 0);
        foe.hurtMarked = true;
        if (foe instanceof Mob mob) { mob.getNavigation().stop(); mob.setJumping(false); }
    }
    static void forget(ServerPlayer p) { RINGS.remove(p.getUUID()); }
    static void clear() { RINGS.clear(); }
}
