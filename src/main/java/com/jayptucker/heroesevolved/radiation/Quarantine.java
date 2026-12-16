package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.FENCE_HEIGHT;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.QUARANTINE_RADIUS;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.QUARANTINE_RANGE;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.QUARANTINE_TICKS;
import static com.jayptucker.heroesevolved.radiation.RadiationGeometry.QUARANTINE_WINDUP;

/**
 * Quarantine (Fallout, December 2026, in Second Leap's old place): the caster points at the ground up to
 * {@link RadiationGeometry#QUARANTINE_RANGE} blocks away. A green ring {@link RadiationGeometry#QUARANTINE_RADIUS} blocks
 * round marks it at once (the spot fixed at the press) and fills over {@link RadiationGeometry#QUARANTINE_WINDUP} ticks;
 * then it closes into a fence of sickly light {@link RadiationGeometry#FENCE_HEIGHT} blocks tall that stands for
 * {@link RadiationGeometry#QUARANTINE_TICKS} ticks, and the ground inside is contaminated (so Half-Life and Catastrophe
 * read it). Each foe's side is taken when it closes: a foe that tries to cross, in or out, is put back on its side and
 * thrown away from the fence, burned for 2 + tier / 2 the first time. A boss is burned but walks through. The kit's only
 * way to hold foes in a place, or keep them out of one; the caster and friends cross freely.
 */
public final class Quarantine {
    /** How far outside the ring a foe is still watched (one tick's walk past the fence is caught). */
    static final double WATCH = 3;

    static final class Fence {
        final ServerPlayer player;
        final ServerLevel level;
        final int tier;
        final Vec3 center;
        final long closes, ends;
        boolean closed;
        /** Each foe's side when the fence closed, or when it first came near (true: inside). */
        final Map<UUID, Boolean> sides = new HashMap<>();
        final Set<UUID> burned = new HashSet<>();

        Fence(ServerPlayer player, int tier, Vec3 center, long now) {
            this.player = player; this.level = player.serverLevel(); this.tier = tier; this.center = center;
            this.closes = now + QUARANTINE_WINDUP;
            this.ends = closes + QUARANTINE_TICKS;
        }
    }
    private static final Map<UUID, Fence> FENCES = new HashMap<>();

    private Quarantine() {}

    public static boolean canUse(ServerPlayer p) { return !p.isSpectator(); }

    static boolean activate(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        Vec3 center = aim(p);
        if (center == null) {
            PowerFeedback.reject(p, "Point at the ground within " + (int) QUARANTINE_RANGE + " blocks to mark a Quarantine.");
            return false;
        }
        FENCES.put(p.getUUID(), new Fence(p, tier, center, level.getGameTime()));
        // The telegraph: the ring is marked now and fills exactly as the fence closes.
        SetPiecePayload.send(level, Piece.RAD_QUARANTINE_MARK, center, center.add(0, 1, 0), (float) QUARANTINE_RADIUS, null);
        SetPiecePayload.send(level, Piece.RAD_LANCE, RadiationService.hand(p), center.add(0, .1, 0), .5F, null);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.6F);
        ArmPosePayload.show(p, ArmPose.RAD_POINT, 10);
        MasteryService.markPowerUse(p, ModAbilities.RADIATION_ID);
        return true;
    }

    /** The ground the caster points at (or under the end of their aim), or null if there is none in reach. */
    static Vec3 aim(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(QUARANTINE_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(look.scale(.1)) : eye.add(look.scale(QUARANTINE_RANGE));
        BlockHitResult down = level.clip(new ClipContext(at.add(0, .2, 0), at.add(0, -QUARANTINE_RANGE, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return down.getType() == HitResult.Type.BLOCK ? down.getLocation() : null;
    }

    static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, Fence> e : List.copyOf(FENCES.entrySet())) {
            Fence fence = e.getValue();
            ServerPlayer p = fence.player;
            if (p.isRemoved() || !p.isAlive() || p.serverLevel() != fence.level) { FENCES.remove(e.getKey()); continue; }
            ServerLevel level = fence.level;
            long now = level.getGameTime();
            if (now < fence.closes) continue;
            if (!fence.closed) close(fence, level);
            if (now >= fence.ends) {
                FENCES.remove(e.getKey());
                level.playSound(null, fence.center.x, fence.center.y, fence.center.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, .9F, 1.4F);
                continue;
            }
            long age = now - fence.closes;
            // Re-sent each second (the seed: the second, so the last one fades out).
            if (age % 20 == 0) SetPiecePayload.sendSeeded(level, Piece.RAD_QUARANTINE, fence.center, fence.center.add(0, FENCE_HEIGHT, 0),
                    (float) QUARANTINE_RADIUS, null, 0, (int) (age / 20));
            hold(fence, level);
        }
    }

    private static void close(Fence fence, ServerLevel level) {
        ServerPlayer p = fence.player;
        fence.closed = true;
        for (LivingEntity t : watched(fence, level)) fence.sides.put(t.getUUID(), inside(fence, t));
        RadiationService.contaminate(p, fence.center, QUARANTINE_RADIUS, RadiationSkills.zoneTicks(p, QUARANTINE_TICKS));
        level.playSound(null, fence.center.x, fence.center.y, fence.center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, 1.2F);
        level.playSound(null, fence.center.x, fence.center.y, fence.center.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.0F, .6F);
    }

    /** One tick of the fence: anything that crossed it is put back. */
    private static void hold(Fence fence, ServerLevel level) {
        ServerPlayer p = fence.player;
        for (LivingEntity t : watched(fence, level)) {
            boolean in = inside(fence, t);
            Boolean side = fence.sides.putIfAbsent(t.getUUID(), in);
            if (side == null || side == in) continue;
            if (fence.burned.add(t.getUUID())) {
                Signatures.hit(t, PowerDamage.of(p), (2 + fence.tier / 2F) * RadiationService.multiplier(p));
                t.igniteForSeconds(2);
            }
            Vec3 out = t.position().subtract(fence.center).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
            Vec3 bounce = fence.center.add(out.scale(QUARANTINE_RADIUS)).add(0, t.getY() - fence.center.y, 0);
            SetPiecePayload.send(level, Piece.RAD_QUARANTINE_HIT, bounce.add(0, t.getBbHeight() / 2, 0), bounce.add(0, t.getBbHeight() / 2, 0).add(out),
                    t.getBbHeight(), null);
            level.playSound(null, bounce.x, bounce.y, bounce.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .7F, 1.5F);
            if (Signatures.boss(t)) { fence.sides.put(t.getUUID(), in); continue; }
            // Back on its own side, just clear of the fence, and thrown away from it.
            double edge = QUARANTINE_RADIUS + (side ? -.4 - t.getBbWidth() / 2 : .4 + t.getBbWidth() / 2);
            Vec3 to = fence.center.add(out.scale(edge)).add(0, t.getY() - fence.center.y, 0);
            t.teleportTo(to.x, t.getY(), to.z);
            Vec3 throwBack = out.scale(side ? -.55 : .55).add(0, .3, 0);
            t.setDeltaMovement(throwBack);
            t.hurtMarked = true;
            if (t instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
            else level.getChunkSource().broadcast(t, new ClientboundTeleportEntityPacket(t));
        }
    }

    /** Foes near enough the fence to be watched: within a walk of it, between its foot and a little over its top. */
    private static List<LivingEntity> watched(Fence fence, ServerLevel level) {
        double r = QUARANTINE_RADIUS + WATCH;
        Vec3 c = fence.center;
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r, c.y - 1.5, c.z - r, c.x + r, c.y + FENCE_HEIGHT + 1, c.z + r),
                t -> RadiationService.hostile(fence.player, t) && horizontal(fence, t) <= r);
    }

    private static double horizontal(Fence fence, LivingEntity t) {
        double dx = t.getX() - fence.center.x, dz = t.getZ() - fence.center.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    static boolean inside(Fence fence, LivingEntity t) { return horizontal(fence, t) < QUARANTINE_RADIUS; }

    // ------------------------------------------------------------------ For tests

    /** Where this caster's Quarantine stands (null with none). */
    public static Vec3 center(ServerPlayer p) { Fence f = FENCES.get(p.getUUID()); return f == null ? null : f.center; }

    /** Whether its fence has closed (false while the ring is still a warning). */
    public static boolean closed(ServerPlayer p) { Fence f = FENCES.get(p.getUUID()); return f != null && f.closed; }

    public static void forget(ServerPlayer p) { FENCES.remove(p.getUUID()); }

    static void clear() { FENCES.clear(); }
}
