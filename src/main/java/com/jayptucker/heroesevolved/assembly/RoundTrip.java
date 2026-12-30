package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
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

import java.util.*;

/**
 * Round Trip (Ballistics, in Recall Angle's old slot): a spinning crystal disc thrown along the aim. It cuts every foe
 * it passes for up to {@link AssemblyGeometry#DISC_RANGE} blocks (a block turns it early, with a flash on the face),
 * then flies home to the thrower's hand through anything in the way, cutting again; each foe is cut at most once a way.
 * Pressing the key again while it is out calls it home at once ({@code MatterAssemblyService.followUp}). It carries
 * {@link AssemblyGeometry#DISC_MATTER} Matter, taken at the throw, which rejoins the orbit when it is caught.
 * <p>
 * The server moves it a step a tick and sends each step as a {@code MATTER_DISC} piece, so the drawing is the server's
 * path; every cut answers with a {@code MATTER_BOUNCE} where it landed.
 */
final class RoundTrip {
    private static final Map<UUID, Disc> DISCS = new HashMap<>();

    private static final class Disc {
        final ServerPlayer owner; final ServerLevel level; final float damage; final long start;
        Vec3 position, direction; double travelled; boolean home;
        /** Foes already cut going out and coming home (by identity). */
        final Set<LivingEntity> cutOut = Collections.newSetFromMap(new IdentityHashMap<>()),
                cutHome = Collections.newSetFromMap(new IdentityHashMap<>());
        Disc(ServerPlayer p, float damage) {
            owner = p; level = p.serverLevel(); this.damage = damage; start = level.getGameTime();
            position = AssemblyMoves.hand(p); direction = p.getLookAngle().normalize();
        }
    }

    private RoundTrip() {}

    static boolean out(ServerPlayer p) { return DISCS.containsKey(p.getUUID()); }

    static boolean cast(ServerPlayer p, int tier) {
        if (DISCS.containsKey(p.getUUID())) return false;
        if (Matter.of(p) < AssemblyGeometry.DISC_MATTER) {
            return AssemblyMoves.refuse(p, "assembly.heroesevolved.no_matter");
        }
        for (int i = 0; i < AssemblyGeometry.DISC_MATTER; i++) Matter.take(p);
        Matter.sync(p, false);
        DISCS.put(p.getUUID(), new Disc(p, AssemblyGeometry.discDamage(tier)));
        ArmPosePayload.show(p, ArmPose.MATTER_BIG_DISC, 16);
        AssemblyMoves.sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.5F);
        AssemblyMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, 1.7F);
        return true;
    }

    /** The second press: a disc on its way out turns for home. True whenever a disc is out, so the press costs nothing. */
    static boolean recall(ServerPlayer p) {
        Disc d = DISCS.get(p.getUUID());
        if (d == null) return false;
        if (!d.home) turn(d);
        return true;
    }

    private static void turn(Disc d) {
        d.home = true;
        d.level.playSound(null, d.position.x, d.position.y, d.position.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .8F, 1.8F);
    }

    static void tick() {
        for (Disc d : List.copyOf(DISCS.values())) {
            if (d.owner.isRemoved() || d.owner.serverLevel() != d.level) { DISCS.remove(d.owner.getUUID()); continue; }
            if (d.level.getGameTime() - d.start >= AssemblyGeometry.DISC_LIFE || !d.level.hasChunkAt(net.minecraft.core.BlockPos.containing(d.position))) {
                // Too long in the air (or somewhere unloaded): it comes home anyway, as Matter.
                caught(d);
                continue;
            }
            step(d);
        }
    }

    private static void step(Disc d) {
        Vec3 start = d.position, end;
        boolean catching = false, turned = false;
        if (!d.home) {
            end = start.add(d.direction.scale(Math.min(AssemblyGeometry.DISC_SPEED, AssemblyGeometry.DISC_RANGE - d.travelled)));
            BlockHitResult block = d.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, d.owner));
            if (block.getType() != HitResult.Type.MISS) {
                // A wall turns it early: a flash and a ring on the face it rang off.
                Vec3 normal = Vec3.atLowerCornerOf(block.getDirection().getNormal());
                end = block.getLocation().add(normal.scale(.15));
                SetPiecePayload.send(d.level, Piece.MATTER_BOUNCE, end, end.add(normal), 1, null);
                d.level.playSound(null, end.x, end.y, end.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, .8F, 1.6F);
                d.home = turned = true;
            }
        } else {
            // Home through anything in its way, straight for the hand.
            Vec3 hand = AssemblyMoves.hand(d.owner), to = hand.subtract(start);
            if (to.length() <= AssemblyGeometry.DISC_HOME_SPEED + AssemblyGeometry.DISC_CATCH) { end = hand; catching = true; }
            else end = start.add(to.normalize().scale(AssemblyGeometry.DISC_HOME_SPEED));
        }
        cut(d, start, end);
        // Any machine of theirs that it passes, it knocks, and that sets it off.
        for (Work w : Works.machines(d.owner)) if (w.level == d.level && w.box().inflate(AssemblyGeometry.DISC_RADIUS).clip(start, end).isPresent()) Machines.go(w, null, w.yaw, false);
        SetPiecePayload.send(d.level, Piece.MATTER_DISC, start, end, (d.home ? 2 : 1) + (catching || turned ? 0 : Shards.GOES_ON), null);
        d.travelled += start.distanceTo(end);
        d.position = end;
        if (catching) { caught(d); return; }
        if (!d.home && d.travelled >= AssemblyGeometry.DISC_RANGE - 1e-3) turn(d);
    }

    /** Every foe the disc's step passes through is cut, once a way. */
    private static void cut(Disc d, Vec3 from, Vec3 to) {
        Vec3 path = to.subtract(from);
        Vec3 dir = path.lengthSqr() < 1e-6 ? d.direction : path.normalize();
        Set<LivingEntity> done = d.home ? d.cutHome : d.cutOut;
        double r = AssemblyGeometry.DISC_RADIUS;
        for (LivingEntity target : d.level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(r + .3),
                t -> MatterAssemblyService.canHarm(d.owner, t))) {
            if (done.contains(target)) continue;
            AABB body = target.getBoundingBox().inflate(r);
            Optional<Vec3> hit = body.clip(from, to);
            if (hit.isEmpty() && !body.contains(from)) continue;
            done.add(target);
            float damage = d.damage;
            if (Signatures.hit(target, d.owner.damageSources().thrown(d.owner, d.owner), damage)) {
                if (!Signatures.boss(target)) target.knockback(.35, -dir.x, -dir.z);
                EvolutionTrials.advance(d.owner, ModAbilities.MATTER_ASSEMBLY_ID);
            }
            Vec3 at = hit.orElse(target.getBoundingBox().getCenter());
            SetPiecePayload.send(d.level, Piece.MATTER_BOUNCE, at, at.subtract(dir), 1, null);
            d.level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, .6F, 1.8F);
        }
    }

    /** Caught (or come home anyway): its Matter rejoins the orbit. */
    private static void caught(Disc d) {
        DISCS.remove(d.owner.getUUID());
        Matter.returned(d.owner, d.position, AssemblyGeometry.DISC_MATTER);
        if (d.position.distanceToSqr(AssemblyMoves.hand(d.owner)) < 9) ArmPosePayload.show(d.owner, ArmPose.MATTER_CALL, 10);
    }

    /** Everything taken apart (Shift plus a key): a disc in the air drops its Matter home at once. */
    static boolean callHome(ServerPlayer p) {
        Disc d = DISCS.get(p.getUUID());
        if (d == null) return false;
        caught(d);
        return true;
    }

    static void forget(ServerPlayer p) { DISCS.remove(p.getUUID()); }
    static void clear() { DISCS.clear(); }
}
