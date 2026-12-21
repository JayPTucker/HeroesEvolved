package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Slapback (Echo Cartographer, December 2026, in Siren Song's old place): one hard note thrown from the mouth that
 * echoes. Its whole path is planned at the throw: up to {@link SonicGeometry#SLAPBACK_LENGTH} blocks, reflecting off
 * up to {@link SonicGeometry#SLAPBACK_BOUNCES} block faces (walls, floors, ceilings) like light off a mirror. Every foe
 * the path passes within {@link SonicGeometry#SLAPBACK_WIDTH} of is struck once, at the tick the note gets there
 * ({@link SonicGeometry#slapbackAt}, the drawing's own speed), for {@link SonicGeometry#slapbackDamage}: louder for every
 * bounce before it. A struck foe glows for the singer alone (she hears where it is) and is nudged along the note.
 *
 * <p>Each leg is drawn as its own {@code SONIC_SLAPBACK} piece sent with the delay it starts after, so the server and
 * the drawing keep one schedule. Bounces play their sound on the same schedule. Runs keep their {@code ServerPlayer}
 * and tick on the server tick ({@code SonicSkills.tick}).
 */
public final class Slapback {
    /** One straight leg of the note's flight: {@code face} is the block face it ends on, null in open air. */
    record Leg(Vec3 from, Vec3 to, double before, int bounce, Direction face) {
        double length() { return from.distanceTo(to); }
    }
    private record Strike(LivingEntity target, int at, float damage, Vec3 point, Vec3 along) {}
    private record Echo(Vec3 at, int tick, int bounce) {}
    private static final class Run {
        final ServerPlayer owner; final ServerLevel level; final long start;
        final List<Strike> strikes; final List<Echo> echoes; final int last;
        Run(ServerPlayer owner, long start, List<Strike> strikes, List<Echo> echoes, int last) {
            this.owner = owner; this.level = owner.serverLevel(); this.start = start; this.strikes = strikes; this.echoes = echoes; this.last = last;
        }
    }
    private static final List<Run> RUNS = new ArrayList<>();
    private static final int MAX_STRUCK = 16;

    private Slapback() {}

    /** The note's whole flight from the mouth along the look: each leg ends on the face it bounces off, or in the air. */
    static List<Leg> path(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 from = SonicGeometry.mouth(p, 1), dir = p.getLookAngle().normalize();
        double left = SonicGeometry.SLAPBACK_LENGTH, before = 0;
        List<Leg> legs = new ArrayList<>();
        for (int bounce = 0; bounce <= SonicGeometry.SLAPBACK_BOUNCES && left > .25; bounce++) {
            Vec3 to = from.add(dir.scale(left));
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK) {
                legs.add(new Leg(from, to, before, bounce, null));
                break;
            }
            Vec3 at = hit.getLocation();
            Direction face = face(level, hit, dir);
            legs.add(new Leg(from, at, before, bounce, face));
            double length = from.distanceTo(at);
            before += length;
            left -= length;
            // Off the face like light off a mirror.
            Vec3 n = Vec3.atLowerCornerOf(face.getNormal());
            dir = dir.subtract(n.scale(2 * dir.dot(n)));
            from = at.add(n.scale(.05));
        }
        return legs;
    }

    /**
     * The face a note flying along {@code dir} bounces off. One that lands exactly on the joint between two blocks of a
     * wall can be told it struck the farther block's side, which the nearer one covers (rounding decides, so it depends
     * on where in the world the wall stands): it then rattled about inside the joint instead of flying back. So a
     * covered face gives way to the open one at that spot that the note flies into most squarely.
     */
    static Direction face(ServerLevel level, BlockHitResult hit, Vec3 dir) {
        BlockPos pos = hit.getBlockPos();
        if (!covered(level, pos, hit.getDirection())) return hit.getDirection();
        Vec3 off = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        Direction best = hit.getDirection();
        double most = 0;
        for (Direction d : Direction.values()) {
            Vec3 normal = Vec3.atLowerCornerOf(d.getNormal());
            double into = -dir.dot(normal);
            if (into <= most || off.dot(normal) < .499 || covered(level, pos, d)) continue;
            best = d;
            most = into;
        }
        return best;
    }

    /** Whether the block next to {@code pos} on that side hides its face completely. */
    private static boolean covered(ServerLevel level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        return level.getBlockState(next).isCollisionShapeFullBlock(level, next);
    }

    static boolean cast(ServerPlayer p, int tier) {
        ServerLevel level = p.serverLevel();
        List<Leg> legs = path(p);
        if (legs.isEmpty()) return false;
        // The first leg that passes each foe strikes it: the legs run in order, so that is the earliest.
        Map<LivingEntity, Strike> first = new LinkedHashMap<>();
        List<Echo> echoes = new ArrayList<>();
        int last = 0;
        for (Leg leg : legs) {
            double length = leg.length();
            last = SonicGeometry.slapbackAt(leg.before + length);
            if (leg.face != null && leg.bounce < SonicGeometry.SLAPBACK_BOUNCES)
                echoes.add(new Echo(leg.to, SonicGeometry.slapbackAt(leg.before + length), leg.bounce + 1));
            if (length < 1e-3) continue;
            Vec3 dir = leg.to.subtract(leg.from).scale(1 / length);
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(leg.from, leg.to).inflate(SonicGeometry.SLAPBACK_WIDTH + 1),
                    t -> SonicService.canHit(p, t))) {
                if (first.containsKey(t) || first.size() >= MAX_STRUCK) continue;
                Vec3 mid = t.getBoundingBox().getCenter();
                double along = mid.subtract(leg.from).dot(dir);
                if (along < 0 || along > length) continue;
                Vec3 on = leg.from.add(dir.scale(along));
                double reach = SonicGeometry.SLAPBACK_WIDTH + t.getBbWidth() * .5;
                if (on.distanceToSqr(mid) > reach * reach || !Signatures.clear(level, on, mid)) continue;
                first.put(t, new Strike(t, SonicGeometry.slapbackAt(leg.before + along), SonicGeometry.slapbackDamage(tier, leg.bounce), on, dir));
            }
        }
        RUNS.add(new Run(p, SonicService.now(p), new ArrayList<>(first.values()), echoes, last));
        // Shown first, so the note leaves the mouth where this gesture puts it.
        ArmPosePayload.show(p, ArmPose.SONIC_CRY, 9);
        for (Leg leg : legs) {
            double startsAt = leg.before / SonicGeometry.SLAPBACK_SPEED;
            int delay = (int) Math.floor(startsAt), late = Math.min(15, (int) ((startsAt - delay) * 16));
            int face = leg.face == null ? 7 : leg.face.ordinal();
            int seed = (level.random.nextInt(1 << 20) << 7) | late << 3 | face;
            SetPiecePayload.sendSeeded(level, Piece.SONIC_SLAPBACK, leg.from, leg.to, 1 + leg.bounce, leg.bounce == 0 ? p : null, delay, seed);
        }
        SonicService.sound(level, p.getEyePosition(), com.jayptucker.heroesevolved.sounds.ModSounds.SONIC_CRY.get(), 0.8F, 1.7F);
        SonicService.sound(level, p.getEyePosition(), SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 1.2F);
        return true;
    }

    static void tick(long now) {
        if (RUNS.isEmpty()) return;
        for (Run run : List.copyOf(RUNS)) {
            ServerPlayer p = run.owner;
            if (!p.isAlive() || p.isRemoved() || p.serverLevel() != run.level || !SonicService.singer(p)) { RUNS.remove(run); continue; }
            long age = now - run.start;
            for (Echo echo : List.copyOf(run.echoes)) {
                if (echo.tick > age) continue;
                run.echoes.remove(echo);
                // Every echo a little higher and louder: it is ringing off the room.
                SonicService.sound(run.level, echo.at, SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 1.2F + .15F * echo.bounce);
                SonicService.sound(run.level, echo.at, SoundEvents.NOTE_BLOCK_BELL.value(), .6F + .1F * echo.bounce, 1.3F + .12F * echo.bounce);
            }
            int landed = 0;
            for (Strike s : List.copyOf(run.strikes)) {
                if (s.at > age) continue;
                run.strikes.remove(s);
                LivingEntity t = s.target;
                if (!t.isAlive() || t.level() != run.level) continue;
                // Moved well off the note's line since the throw: it flew past.
                double reach = SonicGeometry.SLAPBACK_WIDTH + t.getBbWidth() * .5 + 1.5;
                if (t.getBoundingBox().getCenter().distanceToSqr(s.point) > reach * reach) continue;
                SonicService.hit(p, t, s.damage);
                PrivateGlow.glow(p, t, SonicGeometry.SLAPBACK_GLOW);
                if (!Signatures.boss(t)) SonicService.push(t, t.getDeltaMovement().add(s.along.scale(.45)).add(0, .12, 0));
                SonicService.sound(run.level, s.point, SoundEvents.BELL_BLOCK, .7F, 1.9F);
                landed++;
            }
            if (landed > 0) SonicService.addResonance(p, Math.min(12, landed * 4));
            if (age >= run.last && run.strikes.isEmpty()) RUNS.remove(run);
        }
    }

    /** What this singer's notes in flight will strike, and at which tick of the flight (tests' failure messages). */
    static String plan(ServerPlayer p) {
        StringBuilder out = new StringBuilder();
        for (Run run : RUNS) if (run.owner == p) for (Strike s : run.strikes) out.append(s.target.getType().getDescriptionId()).append("@").append(s.at).append(" ");
        return out.toString();
    }

    /** Whether one of this singer's notes is still in flight (tests). */
    static boolean flying(ServerPlayer p) {
        for (Run run : RUNS) if (run.owner == p) return true;
        return false;
    }

    static void forget(ServerPlayer p) { RUNS.removeIf(run -> run.owner == p || run.owner.getUUID().equals(p.getUUID())); }

    static void clear() { RUNS.clear(); }
}
