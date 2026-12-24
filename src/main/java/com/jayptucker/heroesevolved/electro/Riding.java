package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * Ride the Lightning: the wielder becomes the bolt and runs their own line, foe to foe, to step out behind the last. With no
 * line to run it is a streak straight ahead. Held, they stay in it, going round, and nothing can touch them.
 */
final class Riding {
    private static final int ROUND = 60;
    private static final double AHEAD = 12, METAL = 64;

    private Riding() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> {
                if (RodToRod.atRod(p) || Circuit.foes(p).size() > 0) { ElectroMoves.pose(p, ArmPose.ELECTRO_RIDE, 14); Casts.start(new Gather(p)); yield true; }
                yield ahead(p, AHEAD, false);
            }
            case AIR -> BlueJet.launch(p, 3);
            case SPRINT -> ahead(p, 14, true);
            case SNEAK -> metal(p) || line(p) || ahead(p, AHEAD, false);
            case DODGE -> { LivingEntity foe = ElectroMoves.attacker(p, 16); yield foe == null ? line(p) || ahead(p, AHEAD, false) : round(p, foe); }
        };
    }

    /** A breath before it goes: a tap runs the line; held, they stay in it, or from a lightning rod go looking for another. */
    static final class Gather extends ElectroMoves.Busy {
        Gather(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!Press.held(p, Move.RIDE.key)) { if (!line(p)) ahead(p, AHEAD, false); return false; }
            if (age < Press.HOLD) return true;
            if (RodToRod.atRod(p)) Casts.start(new RodToRod(p)); else Casts.start(new Going(p));
            return false;
        }
    }

    // ---- Along the line

    private static boolean line(ServerPlayer p) {
        List<LivingEntity> foes = Circuit.foes(p);
        if (foes.isEmpty()) return false;
        Vec3 from = p.position();
        LivingEntity last = foes.getLast();
        Vec3 way = last.position().subtract(foes.size() > 1 ? foes.get(foes.size() - 2).position() : from).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? StyleHits.level(p) : way.normalize();
        Vec3 out = behind(p, last, way);
        if (out == null) { ElectroMoves.say(p, "electro.heroesevolved.no_room"); return false; }
        List<Vec3> route = new ArrayList<>();
        route.add(from);
        LivingEntity carried = ElectroMoves.has(p, "take_one_along") && foes.size() > 1 && !Casts.boss(foes.getFirst()) ? foes.getFirst() : null;
        for (LivingEntity t : foes) {
            route.add(t.position());
            if (t != carried) ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT * .7));
        }
        route.add(out);
        draw(p, route);
        arrive(p, out, way.reverse());
        if (carried != null) {
            // Dragged along, and thrown into the last of them.
            Vec3 drop = last.position().subtract(way.scale(1.4)).add(0, .3, 0);
            if (level(p).noCollision(carried, carried.getBoundingBox().move(drop.subtract(carried.position())))) carried.teleportTo(drop.x, drop.y, drop.z);
            Casts.hurl(p, carried, way.scale(1.1).add(0, .2, 0), ElectroMoves.damage(p, BOLT * 1.5));
        }
        return true;
    }
    private static ServerLevel level(ServerPlayer p) { return p.serverLevel(); }

    /** Somewhere to stand past {@code t}, coming at it along {@code way}; or beside it; null in a crush. */
    static Vec3 behind(ServerPlayer p, LivingEntity t, Vec3 way) {
        double off = t.getBbWidth() * .5 + 1.1;
        for (double turn : new double[]{0, .6, -.6, 1.3, -1.3, 2.2, -2.2, Math.PI}) for (double up : new double[]{0, 1, .5, -1}) {
            Vec3 at = t.position().add(way.yRot((float) turn).scale(off)).add(0, up, 0);
            if (SpeedService.safe(p, at) && EntityCarryService.canTravelTo(p, at)) return at;
        }
        return null;
    }

    private static void draw(ServerPlayer p, List<Vec3> route) {
        // Each segment is one piece (its seed the segment); the first is bound to the rider, and
        // client/effects/ElectricalAfterimages leaves their charged facade standing where they left.
        for (int i = 1; i < route.size(); i++) seeded(p.serverLevel(), Piece.ELECTRO_RIDE, route.get(i - 1), route.get(i), 1, i == 1 ? p : null, i);
    }

    private static void arrive(ServerPlayer p, Vec3 at, Vec3 facing) {
        ElectroMoves.sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .7F, 1.6F);
        ElectroMoves.pose(p, ArmPose.ELECTRO_RIDE, 12);
        float yaw = facing == null || facing.horizontalDistanceSqr() < 1e-4 ? p.getYRot() : (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, p.getXRot());
        p.absMoveTo(at.x, at.y, at.z);
        p.resetFallDistance();
        StyleMotion.cushion(p, 40);
        ElectroMoves.sound(p, at, ModSounds.ELECTRO_BOLT.get(), .7F, 1.1F);
        ScreenTintPayload.send(p, 0x40AACCFF, 6, ScreenTintPayload.Style.FLASH);
        ElectroService.flashLight(p.serverLevel(), at.add(0, 1, 0), 4);
    }

    /** Once round whoever swung, which leaves them wound twice, and out behind them. */
    private static boolean round(ServerPlayer p, LivingEntity foe) {
        Vec3 way = foe.position().subtract(p.position()).multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? StyleHits.level(p) : way.normalize();
        Vec3 out = behind(p, foe, way);
        if (out == null) return false;
        List<Vec3> route = new ArrayList<>();
        route.add(p.position());
        double r = foe.getBbWidth() * .5 + 1;
        for (int i = 0; i <= 6; i++) route.add(foe.position().add(way.reverse().yRot((float) (i * Math.PI / 3)).scale(r)));
        route.add(out);
        draw(p, route);
        arrive(p, out, way.reverse());
        ElectroService.shock(p, foe, ElectroMoves.damage(p, BOLT));
        if (Circuit.link(p, foe, 1, false)) Circuit.link(p, foe, 1, true);
        return true;
    }

    /** In the line and going round it. Nothing can touch them; let go, they step out where they look. */
    static final class Going extends ElectroMoves.Busy {
        private int next, stuck, laps;
        private Vec3 was;
        Going(ServerPlayer p) {
            super(p);
            was = p.position();
            ElectroMoves.flag(p, ElectroMoves.RIDING, true);
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ROUND + 5, 0, false, false, false));
            ElectroMoves.sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .7F, 1.6F);
            ElectroMoves.pose(p, ArmPose.ELECTRO_RIDE, ROUND + 8);
        }

        @Override protected boolean tick() {
            List<LivingEntity> foes = Circuit.foes(p);
            if (foes.isEmpty() || !Press.held(p, Move.RIDE.key) || age > ROUND || !OverexertionService.drain(p, .5)) return false;
            StyleMotion.evade(p, 3);
            p.resetFallDistance();
            if (next >= foes.size()) { next = 0; laps++; }
            LivingEntity t = foes.get(next);
            Vec3 goal = t.position().add(0, .3, 0), gap = goal.subtract(p.position());
            stuck = p.position().distanceToSqr(was) < .04 ? stuck + 1 : 0;
            was = p.position();
            if (gap.lengthSqr() < 2.6 || stuck > 5) {
                if (stuck > 5) { Vec3 out = behind(p, t, StyleHits.level(p)); if (out != null) StyleHits.blink(p, out); stuck = 0; }
                ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT * .35), true);
                ElectroMoves.show(p, Piece.ELECTRO_PULSE, Casts.centre(t), Casts.centre(t), .8, null);
                next++;
                return true;
            }
            StyleMotion.push(p, gap.normalize().scale(Math.min(1.5, gap.length() * .7)));
            if (age % 3 == 0) ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ZAP.get(), .35F, 1.2F);
            return true;
        }

        @Override protected void end() {
            ElectroMoves.flag(p, ElectroMoves.RIDING, false);
            p.removeEffect(MobEffects.INVISIBILITY);
            StyleMotion.cushion(p, 60);
            if (!p.isAlive()) return;
            StyleMotion.push(p, p.getLookAngle().scale(1.1).add(0, .25, 0));
            ElectroMoves.pose(p, ArmPose.ELECTRO_RELEASE, 10);
            ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_BOLT.get(), .7F, 1.15F);
            ElectroService.flashLight(level, p.position().add(0, 1, 0), 4);
        }
    }

    // ---- Straight ahead, along the ground

    private static boolean ahead(ServerPlayer p, double far, boolean joins) {
        double most = AbilityRanges.ranged(far);
        Vec3 direction = Vec3.directionFromRotation(0, p.getYRot()), start = p.position();
        // The bolt runs along the ground. Ridden mid-jump, it starts from the ground under you.
        Vec3 grounded = settle(p, start);
        if (grounded == null) return false;
        Vec3 end = start;
        List<Vec3> route = new ArrayList<>();
        route.add(start);
        if (grounded.distanceToSqr(start) > 1e-6) { append(route, grounded); end = grounded; }
        Vec3 step = direction.scale(.5);
        for (double distance = .5; distance <= most; distance += .5) {
            Vec3 next = end.add(step);
            if (!clear(p, end, next)) {
                Vec3 ledge = null;
                for (double rise : new double[]{.6, 1.05}) {
                    Vec3 lifted = end.add(0, rise, 0);
                    if (clear(p, end, lifted) && clear(p, lifted, lifted.add(step))) { ledge = lifted; break; }
                }
                if (ledge == null) break;
                append(route, ledge);
                next = ledge.add(step);
            }
            // Down slopes and off steps with the ground; at the edge of a deeper drop, the ride ends.
            Vec3 landed = settle(p, next);
            if (landed == null) break;
            append(route, next); append(route, landed);
            end = landed;
        }
        if (end.distanceToSqr(start) < 1) return false;
        Set<UUID> struck = new HashSet<>();
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, bounds(route).inflate(RIDE_RADIUS, 1.5, RIDE_RADIUS),
                t -> StyleHits.hostile(p, t) && touches(p, t, route, RIDE_RADIUS))) {
            ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT));
            Circuit.link(p, t, 1, false);
            struck.add(t.getUUID());
        }
        draw(p, route);
        if (ElectroMoves.has(p, "leave_it_on")) scar(p, route, struck);
        arrive(p, end, null);
        if (joins) StyleMotion.push(p, direction.scale(.5));
        return true;
    }

    /** Leave It On: the way they went stays live. */
    private static void scar(ServerPlayer p, List<Vec3> route, Set<UUID> struck) {
        List<Vec3> path = new ArrayList<>();
        path.add(ElectroService.ground(p.serverLevel(), route.getFirst(), .04, 4));
        for (int i = 1; i < route.size(); i++) {
            Vec3 from = route.get(i - 1), to = route.get(i);
            int samples = Math.max(1, (int) Math.ceil(from.distanceTo(to) / .75));
            for (int k = 1; k <= samples; k++) append(path, ElectroService.ground(p.serverLevel(), from.lerp(to, k / (double) samples), .04, 4));
        }
        for (int i = 1; i < path.size(); i++) ElectroMoves.show(p, Piece.ELECTRO_SCAR, path.get(i - 1), path.get(i), 1, null);
        AABB box = bounds(path);
        ElectroMoves.each(p, SCAR_TICKS, age -> {
            if (age % 2 != 0) return;
            for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, box.inflate(SCAR_RADIUS, 1.5, SCAR_RADIUS),
                    t -> StyleHits.hostile(p, t) && !struck.contains(t.getUUID()) && touches(p, t, path, SCAR_RADIUS))) {
                struck.add(t.getUUID());
                ElectroMoves.show(p, Piece.ELECTRO_PULSE, t.position(), t.position(), 1, null);
                ElectroService.shock(p, t, ElectroMoves.damage(p, KNOT));
                Circuit.link(p, t, 1, false);
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            }
        });
    }

    /** The ground under {@code point} within {@link ElectroGeometry#RIDE_DROP}, or null over a deeper drop (or water too deep to stand in). */
    private static Vec3 settle(ServerPlayer p, Vec3 point) {
        Vec3 fell = SpeedService.sweptFrom(p, point, new Vec3(0, -RIDE_DROP, 0), at -> EntityCarryService.canTravelTo(p, at), true);
        if (fell.y <= point.y - RIDE_DROP + 1e-6) return null;
        // The sweep moves in quarter blocks: close the last gap to the floor.
        double low = fell.y - .25, high = fell.y;
        for (int i = 0; i < 6; i++) {
            double middle = (low + high) / 2;
            if (SpeedService.safe(p, new Vec3(fell.x, middle, fell.z))) high = middle; else low = middle;
        }
        return new Vec3(fell.x, high, fell.z);
    }
    private static boolean clear(ServerPlayer p, Vec3 from, Vec3 to) {
        return SpeedService.sweptFrom(p, from, to.subtract(from), at -> EntityCarryService.canTravelTo(p, at), true).distanceToSqr(to) < 1e-6;
    }
    /** Only turns and changes of height need a waypoint on the wire. */
    private static void append(List<Vec3> route, Vec3 next) {
        int size = route.size();
        Vec3 last = route.getLast();
        if (next.distanceToSqr(last) < 1e-6) return;
        if (size > 1 && last.subtract(route.get(size - 2)).normalize().dot(next.subtract(last).normalize()) > .9999) route.set(size - 1, next);
        else route.add(next);
    }
    private static AABB bounds(List<Vec3> path) {
        AABB box = new AABB(path.getFirst(), path.getFirst());
        for (Vec3 point : path) box = box.minmax(new AABB(point, point));
        return box;
    }
    private static boolean touches(ServerPlayer p, LivingEntity t, List<Vec3> path, double radius) {
        Vec3 feet = t.position();
        for (int i = 1; i < path.size(); i++) {
            Vec3 start = path.get(i - 1), delta = path.get(i).subtract(start);
            double along = Math.clamp(feet.subtract(start).dot(delta) / Math.max(1e-6, delta.lengthSqr()), 0, 1);
            Vec3 point = start.add(delta.scale(along));
            if (feet.subtract(point).horizontalDistanceSqr() <= radius * radius && Math.abs(feet.y - point.y) <= 1.25
                    && ElectroService.visible(p, point.add(0, .55, 0), Casts.centre(t))) return true;
        }
        return false;
    }

    // ---- Through metal

    /** Into a rail, a chain or a cable, and out of its far end. */
    private static boolean metal(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(6)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        BlockPos in = hit.getType() == HitResult.Type.BLOCK && Conduction.conductive(level.getBlockState(hit.getBlockPos())) ? hit.getBlockPos() : Conduction.touching(p);
        if (in == null) return false;
        List<BlockPos> run = farEnd(p, level, in, null);
        Vec3 out = null;
        BlockPos at = null;
        for (int i = run.size() - 1; i > 0 && out == null; i--) {
            at = run.get(i);
            if (at.distSqr(in) < 9) break;
            for (Vec3 near : beside(at)) if (SpeedService.safe(p, near) && EntityCarryService.canTravelTo(p, near)) { out = near; break; }
        }
        if (out == null) return false;
        ElectroMoves.show(p, Piece.ELECTRO_ARC, p.position().add(0, 1, 0), Vec3.atCenterOf(in), 1.4, null);
        ElectroMoves.show(p, Piece.ELECTRO_ARC, Vec3.atCenterOf(at), out.add(0, 1, 0), 1.4, null);
        for (int i = 1, end = run.indexOf(at); i <= end && i < 64; i++)
            ElectroGeometry.show(level, Piece.ELECTRO_THREAD, Vec3.atCenterOf(run.get(i - 1)).add(0, .53, 0), Vec3.atCenterOf(run.get(i)).add(0, .53, 0), .8, null, i / 16);
        arrive(p, out, null);
        return true;
    }
    private static double reach(BlockPos at, BlockPos in, Vec3 look) {
        return look == null ? at.distSqr(in) : (at.getX() - in.getX()) * look.x + (at.getY() - in.getY()) * look.y + (at.getZ() - in.getZ()) * look.z;
    }
    static List<Vec3> beside(BlockPos at) {
        List<Vec3> out = new ArrayList<>();
        out.add(Vec3.atBottomCenterOf(at.above())); out.add(Vec3.atBottomCenterOf(at));
        for (Direction d : Direction.Plane.HORIZONTAL) { out.add(Vec3.atBottomCenterOf(at.relative(d))); out.add(Vec3.atBottomCenterOf(at.relative(d).below())); }
        out.add(Vec3.atBottomCenterOf(at.below(2)));
        return out;
    }
    /**
     * The way along connected metal to the end of it furthest from {@code in} (within {@link #METAL} blocks), {@code in} first;
     * with {@code look}, the end furthest off that way.
     */
    static List<BlockPos> farEnd(ServerPlayer p, ServerLevel level, BlockPos in, Vec3 look) {
        java.util.Map<BlockPos, BlockPos> from = new java.util.HashMap<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        from.put(in, in); open.add(in);
        BlockPos far = in;
        while (!open.isEmpty() && from.size() < 1200) {
            BlockPos at = open.poll();
            if (reach(at, in, look) > reach(far, in, look)) far = at;
            // Rails and chains go up and round a corner by their edges, so all twenty-six neighbours count.
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (from.containsKey(near) || near.distSqr(in) > METAL * METAL || !level.hasChunkAt(near) || !Conduction.conductive(level.getBlockState(near))) continue;
                BlockPos next = near.immutable();
                from.put(next, at); open.add(next);
            }
        }
        List<BlockPos> run = new ArrayList<>();
        for (BlockPos at = far; ; at = from.get(at)) { run.add(at); if (at.equals(in)) break; }
        java.util.Collections.reverse(run);
        return run;
    }
}
