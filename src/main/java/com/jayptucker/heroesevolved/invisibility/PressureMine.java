package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pressure Mine (Pressure, December 2026): you press a knot of force into the ground where you aim (at a foe's feet if
 * you aim at one), up to {@link ForceGeometry#MINE_RANGE} blocks away, for {@link ForceGeometry#MINE_TICKS} ticks. When a
 * foe comes within {@link ForceGeometry#MINE_TRIGGER} blocks of it, or when you press again (free), it is lit: its reach
 * flares on the ground for {@link ForceGeometry#MINE_FUSE} ticks, seen by everyone even with Unseen Constructs, and then
 * it bursts at the spot fixed when it was pressed in: {@link ForceGeometry#mineDamage} to foes within
 * {@link ForceGeometry#MINE_RADIUS} blocks in a clear line, thrown up and out (a boss only struck).
 *
 * <p>One mine a caster; it keeps its {@code ServerPlayer} and ticks on {@code ForceFieldService}'s tick. Pressing it in
 * is a force move (it gives a faded caster away unless cast fully unseen with Unseen Force, which then also makes the
 * blast 40% harder); the burst, perhaps far from you, gives nobody away.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PressureMine {
    private static final class Mine {
        final ServerPlayer owner; final ServerLevel level; final Vec3 at; final long armed, until; final boolean unseen; final int tier;
        long fuseAt = -1;
        Mine(ServerPlayer owner, Vec3 at, long now, boolean unseen, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.at = at; this.unseen = unseen; this.tier = tier;
            this.armed = now + ForceGeometry.MINE_PLANT; this.until = now + ForceGeometry.MINE_TICKS;
        }
    }
    private static final Map<UUID, Mine> MINES = new HashMap<>();

    private PressureMine() {}

    /** Where the mine would be pressed in now: the ground under the foe you aim at, or the ground you aim at; or null. */
    public static Vec3 spot(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        LivingEntity foe = Targeting.livingEntityInSight(p, ForceGeometry.MINE_RANGE, e -> ForceFieldService.foe(p, e));
        Vec3 from;
        if (foe != null) from = foe.position().add(0, .5, 0);
        else {
            Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(AbilityRanges.ranged(ForceGeometry.MINE_RANGE)));
            var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK) return null;
            // Just off the face it struck, so a wall's face finds the floor at its foot.
            from = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.3));
        }
        return ground(level, from);
    }

    /** The top of the first solid block at or below {@code from}, within four blocks; null over a drop. */
    private static Vec3 ground(ServerLevel level, Vec3 from) {
        BlockPos start = BlockPos.containing(from);
        for (int d = 0; d <= 4; d++) {
            BlockPos pos = start.below(d);
            if (!level.hasChunkAt(pos)) return null;
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            return new Vec3(from.x, top, from.z);
        }
        return null;
    }

    public static boolean canUse(ServerPlayer p) { return PowerRules.canAct(p) && spot(p) != null; }

    static boolean plant(ServerPlayer p) {
        if (!PowerRules.canAct(p)) return false;
        Vec3 at = spot(p);
        if (at == null) return false;
        boolean unseen = ForceFieldService.unseenCast(p);
        Mine mine = new Mine(p, at, p.serverLevel().getGameTime(), unseen, ForceFieldService.level(p));
        MINES.put(p.getUUID(), mine);
        // A low sweep of the hand: the bead leaves it and is pressed flat into the ground.
        ArmPosePayload.show(p, ArmPose.FORCE_BUILD, 12);
        ForceFieldService.show(p, Piece.FORCE_MINE, at, ForceFieldService.hand(p), (float) ForceGeometry.MINE_RADIUS, null, true);
        ForceFieldService.sound(mine.level, at, SoundEvents.AMETHYST_BLOCK_PLACE, 1, .8F);
        ForceFieldService.sound(mine.level, at, SoundEvents.BEACON_ACTIVATE, .5F, 1.9F);
        ForceFieldService.cast(p, unseen);
        return true;
    }

    /** The free second press: your mine is lit. False with none waiting, so the key presses in a new one. */
    public static boolean detonate(ServerPlayer p) {
        Mine m = MINES.get(p.getUUID());
        if (m == null || p.level() != m.level) return false;
        if (m.fuseAt < 0) light(m, m.level.getGameTime());
        // Closing the hand sets it off.
        ArmPosePayload.show(p, ArmPose.FORCE_CRUSH, 10);
        return true;
    }

    private static void light(Mine m, long now) {
        m.fuseAt = now + ForceGeometry.MINE_FUSE;
        // The telegraph: everyone sees its reach flare, Unseen Constructs or not.
        SetPiecePayload.send(m.level, Piece.FORCE_MINE_FUSE, m.at, m.at.add(0, 1, 0), (float) ForceGeometry.MINE_RADIUS, null);
        ForceFieldService.sound(m.level, m.at, SoundEvents.BEACON_POWER_SELECT, 1, 1.6F);
        ForceFieldService.sound(m.level, m.at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .7F);
    }

    static void tick(long time) {
        if (MINES.isEmpty()) return;
        for (Mine m : List.copyOf(MINES.values())) {
            ServerPlayer p = m.owner;
            if (MINES.get(p.getUUID()) != m) continue;
            if (p.isRemoved() || p.level() != m.level) { MINES.remove(p.getUUID(), m); continue; }
            // An unloaded spot neither looks for foes nor bursts; it waits (or runs out).
            boolean loaded = m.level.hasChunkAt(BlockPos.containing(m.at));
            if (m.fuseAt >= 0) {
                if (time >= m.fuseAt && loaded) { MINES.remove(p.getUUID(), m); burst(m); }
                continue;
            }
            if (time >= m.until) {
                MINES.remove(p.getUUID(), m);
                ForceFieldService.show(p, Piece.FORCE_RIPPLE, m.at.add(0, .05, 0), m.at.add(0, 1.05, 0), 1.2F, null, true);
                continue;
            }
            if (!loaded) continue;
            if (time >= m.armed && tripped(m)) { light(m, time); continue; }
            if ((m.until - time) % ForceGeometry.MINE_RESEND == 0)
                ForceFieldService.show(p, Piece.FORCE_MINE, m.at, m.at, (float) ForceGeometry.MINE_RADIUS, null, true);
        }
    }

    /** A foe within reach of it: across, and not far above or below. */
    private static boolean tripped(Mine m) {
        double r = ForceGeometry.MINE_TRIGGER, h = ForceGeometry.MINE_TRIGGER_HEIGHT;
        return !m.level.getEntitiesOfClass(LivingEntity.class, new AABB(m.at, m.at).inflate(r, h, r),
                e -> ForceFieldService.foe(m.owner, e) && e.position().subtract(m.at).horizontalDistanceSqr() <= r * r).isEmpty();
    }

    private static void burst(Mine m) {
        ServerPlayer p = m.owner;
        Vec3 centre = m.at.add(0, .5, 0);
        double r = ForceGeometry.MINE_RADIUS;
        for (LivingEntity t : m.level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(r),
                e -> e != p && ForceFieldService.foe(p, e))) {
            Vec3 body = ForceGeometry.bubbleCentre(t);
            double d = body.distanceTo(centre);
            if (d > r || !Signatures.clear(m.level, centre, body)) continue;
            ForceFieldService.hurt(p, t, ForceGeometry.mineDamage(m.tier, d), m.unseen);
            if (Signatures.boss(t)) continue;
            Vec3 out = body.subtract(centre).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize();
            ForceFieldService.throwAway(t, out.scale(.5 + .6 * (1 - d / r)).add(0, .75, 0));
        }
        CameraShakePayload.sendAround(m.level, centre, 24, .6F, 10);
        ForceFieldService.sound(m.level, centre, SoundEvents.WIND_CHARGE_BURST.value(), 2, .8F);
        ForceFieldService.sound(m.level, centre, SoundEvents.GENERIC_EXPLODE.value(), .7F, 1.6F);
    }

    /** Whether this player has a mine down (tests, the HUD), and whether it is lit. */
    public static boolean planted(ServerPlayer p) { return MINES.containsKey(p.getUUID()); }
    public static boolean lit(ServerPlayer p) { Mine m = MINES.get(p.getUUID()); return m != null && m.fuseAt >= 0; }
    /** Where this player's mine is, or null (tests). */
    public static Vec3 where(ServerPlayer p) { Mine m = MINES.get(p.getUUID()); return m == null ? null : m.at; }

    public static void forget(ServerPlayer p) { MINES.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { MINES.clear(); }
}
