package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wrong Door (Breaching, December 2026; it took the slot of Wayfarer, now Breach's Rank III reward). A tear opens round
 * the foe the viber aims at and holds it for {@code VibeGeometry.DOOR_HOLD} ticks; a second press (free) drops it out
 * of a second tear where the viber looks, so a breach is used on someone rather than by them: over a drop, into water,
 * among friends, into a lock's ring. Left alone, the tear throws it {@code DOOR_AWAY} blocks farther from the viber. It
 * comes out knocked out of step ({@code VibeService.desync}: slowed, and a speedster out of phase). A boss, or anything
 * held in stopped time, is never moved: it is only knocked out of step.
 *
 * <p>Holds keep their {@code ServerPlayer} and tick from {@link VibeService#tick}; the foe is put back where it was
 * caught every tick it strays. Only foes ({@code VibeService.hostile}, so a player only where PvP allows).
 */
public final class WrongDoor {
    private static final class Hold {
        final ServerPlayer owner;
        final ServerLevel level;
        final LivingEntity foe;
        final Vec3 anchor;
        final long until;

        Hold(ServerPlayer owner, LivingEntity foe, long until) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.foe = foe;
            this.anchor = foe.position();
            this.until = until;
        }
    }

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    /** The distances a foe left alone is tried at, farthest first, when the first is no place to stand. */
    private static final double[] AWAY = {VibeGeometry.DOOR_AWAY, 8, 6, 4};
    private static final double[] LIFTS = {0, .5, 1, 1.5, 2};

    private WrongDoor() {}

    /** The foe the tear would open round now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, VibeGeometry.DOOR_RANGE, t -> VibeService.hostile(p, t));
    }

    /** Whether there is a foe to open the tear round, explaining why not. */
    static boolean canOpen(ServerPlayer p) {
        if (!VibeService.ready(p)) return false;
        return aim(p) != null || VibeBreaches.fail(p, "door_nobody");
    }

    /** The press: a tear round the foe you aim at, which holds it until the second press or its time runs out. */
    static boolean open(ServerPlayer p) {
        if (!VibeService.ready(p)) return false;
        LivingEntity foe = aim(p);
        if (foe == null) return false;
        Hold old = HOLDS.remove(p.getUUID());
        if (old != null) letGo(old);
        ServerLevel level = p.serverLevel();
        Vec3 center = foe.getBoundingBox().getCenter();
        Vec3 toward = p.getEyePosition().subtract(center).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? StyleOps.facing(p).reverse() : toward.normalize();
        ArmPosePayload.show(p, ArmPose.VIBE_MARK, 14);
        StyleOps.sound(level, center, ModSounds.VIBE_BREACH.get(), .75F, 1.3F);
        if (immovable(foe)) {
            // Too big for the door, or held in stopped time: the tear only shakes it.
            VibeService.desync(foe, VibeGeometry.DOOR_DAZE);
            SetPiecePayload.send(level, Piece.VIBE_HIT, center, center.subtract(toward), 1.3F, foe);
            return true;
        }
        if (foe.isPassenger()) foe.stopRiding();
        HOLDS.put(p.getUUID(), new Hold(p, foe, now(p) + VibeGeometry.DOOR_HOLD));
        foe.setDeltaMovement(Vec3.ZERO);
        SetPiecePayload.send(level, Piece.VIBE_DOOR, center, center.add(toward), 1, foe);
        return true;
    }

    /**
     * The free second press: the foe drops out of a second tear where you look. With nowhere there for it to come out
     * the press is refused, free, and the tear keeps holding it. False with no hold, so the key casts anew.
     */
    static boolean send(ServerPlayer p) {
        Hold hold = HOLDS.get(p.getUUID());
        if (hold == null) return false;
        Vec3 exit = aimedExit(p, hold.foe);
        if (exit == null) {
            VibeBreaches.fail(p, "door_no_exit");
            return true;
        }
        ArmPosePayload.show(p, ArmPose.VIBE_PUNCH, 12);
        through(hold, exit);
        return true;
    }

    /** Where you look, up to {@code DOOR_EXIT_RANGE}: on a floor it stands on it, against a wall in front of it, in the air it falls. */
    static Vec3 aimedExit(ServerPlayer p, LivingEntity foe) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(aim.scale(VibeGeometry.DOOR_EXIT_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 feet;
        if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == Direction.UP) feet = hit.getLocation();
        else {
            Vec3 point = hit.getType() == HitResult.Type.MISS ? hit.getLocation()
                    : hit.getLocation().subtract(aim.scale(.35 + foe.getBbWidth() * .5));
            feet = point.subtract(0, foe.getBbHeight() * .5, 0);
        }
        if (feet.distanceToSqr(foe.position()) < 1) return null;
        for (double lift : LIFTS) {
            Vec3 at = feet.add(0, lift, 0);
            if (fits(foe, level, at)) return at;
        }
        return null;
    }

    /** Where a foe left alone comes out: farther from the viber along the line between them, on the ground. */
    static Vec3 away(ServerPlayer p, LivingEntity foe) {
        ServerLevel level = (ServerLevel) foe.level();
        Vec3 out = foe.position().subtract(p.position()).multiply(1, 0, 1);
        out = out.lengthSqr() < 1e-4 ? StyleOps.facing(p) : out.normalize();
        for (double distance : AWAY) {
            Vec3 ground = StyleOps.ground(level, foe.position().add(out.scale(distance)).add(0, 1.5, 0));
            for (double lift : LIFTS) {
                Vec3 at = ground.add(0, lift, 0);
                if (fits(foe, level, at)) return at;
            }
        }
        return null;
    }

    private static boolean fits(LivingEntity foe, ServerLevel level, Vec3 at) {
        AABB box = foe.getDimensions(foe.getPose()).makeBoundingBox(at);
        if (box.minY < level.getMinBuildHeight() || box.maxY >= level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(box) || !level.hasChunkAt(BlockPos.containing(at))) return false;
        return level.noCollision(foe, box);
    }

    static boolean immovable(LivingEntity foe) { return Signatures.boss(foe) || SpaceTimeService.holder(foe) != null; }

    /** The foe goes through: out of the tear round it and out of one at {@code exit}, knocked out of step. */
    private static void through(Hold hold, Vec3 exit) {
        HOLDS.remove(hold.owner.getUUID(), hold);
        LivingEntity foe = hold.foe;
        Vec3 from = foe.getBoundingBox().getCenter();
        if (exit == null) {
            letGo(hold);
            return;
        }
        place(foe, exit);
        foe.resetFallDistance();
        VibeService.desync(foe, VibeGeometry.DOOR_DAZE);
        ServerLevel level = hold.level;
        Vec3 out = exit.add(0, foe.getBbHeight() * .5, 0);
        SetPiecePayload.send(level, Piece.VIBE_DOOR_OUT, from, out, 1, foe);
        StyleOps.sound(level, from, ModSounds.VIBE_SHUT.get(), .7F, 1.2F);
        StyleOps.sound(level, out, ModSounds.VIBE_BREACH.get(), .8F, 1.5F);
    }

    /** The tear lets go without sending it anywhere (the viber is gone, or the foe is). */
    private static void letGo(Hold hold) {
        HOLDS.remove(hold.owner.getUUID(), hold);
        if (!hold.foe.isAlive() || hold.foe.level() != hold.level) return;
        Vec3 at = hold.foe.getBoundingBox().getCenter();
        SetPiecePayload.send(hold.level, Piece.VIBE_DOOR_OUT, at, at, 0, hold.foe);
    }

    private static void place(LivingEntity foe, Vec3 at) {
        if (foe instanceof ServerPlayer player) {
            player.teleportTo(player.serverLevel(), at.x, at.y, at.z, Set.of(), player.getYRot(), player.getXRot());
        } else {
            foe.teleportTo(at.x, at.y, at.z);
            if (foe.position().distanceToSqr(at) > 1e-6) foe.moveTo(at.x, at.y, at.z, foe.getYRot(), foe.getXRot());
            foe.hurtMarked = true;
            ((ServerLevel) foe.level()).getChunkSource().broadcast(foe, new ClientboundTeleportEntityPacket(foe));
        }
        foe.setDeltaMovement(Vec3.ZERO);
    }

    static void tick(MinecraftServer server) {
        if (HOLDS.isEmpty()) return;
        for (Hold hold : List.copyOf(HOLDS.values())) {
            ServerPlayer p = hold.owner;
            if (HOLDS.get(p.getUUID()) != hold || p.server != server) continue;
            LivingEntity foe = hold.foe;
            if (!VibeService.ready(p) || p.serverLevel() != hold.level || !foe.isAlive() || foe.isRemoved()
                    || foe.level() != hold.level || immovable(foe)) {
                letGo(hold);
                continue;
            }
            if (now(p) >= hold.until) {
                through(hold, away(p, foe));
                continue;
            }
            // Caught in the tear: it stays where it was caught.
            if (foe.position().distanceToSqr(hold.anchor) > .09) place(foe, hold.anchor);
            else foe.setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Whether a tear holds a foe for this viber, waiting for the second press. For tests and the HUD. */
    public static boolean holding(ServerPlayer p) { return HOLDS.containsKey(p.getUUID()); }

    static void forget(ServerPlayer p) {
        Hold hold = HOLDS.remove(p.getUUID());
        if (hold != null) letGo(hold);
    }

    static void clear() { HOLDS.clear(); }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
}
