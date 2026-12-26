package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Rising Mountain, six ways: a whole disc of the ground comes up with everyone on it, and goes home. */
final class Mountains {
    private Mountains() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> { BlockPos under = GeoMoves.under(p, 24); yield under == null ? GeoMoves.refuse(p, "density.heroesevolved.no_earth_there") : raise(p, under, GeoGeometry.DISC_R, How.RIDDEN); }
            case SPRINT -> crack(p, GeoGeometry.CRACK, false);
            case SNEAK -> at(p, How.OVER);
            case DODGE -> {
                LivingEntity foe = GeoMoves.attacker(p, 12);
                BlockPos under = foe == null ? null : Pits.top(p.serverLevel(), foe.blockPosition().below(), 2, GeoMoves.has(p, GeoNodes.METAL));
                yield under == null ? at(p, How.UP) : raise(p, under, GeoGeometry.SMALL_R, How.UP);
            }
            default -> at(p, GeoMoves.has(p, GeoNodes.PANCAKE) ? How.OVER : How.UP);
        };
    }
    private static boolean at(ServerPlayer p, How how) {
        BlockPos ground = GeoMoves.earth(p, GeoGeometry.MOUNTAIN_AIM, true);
        return ground == null ? GeoMoves.refuse(p, "density.heroesevolved.no_earth_there") : raise(p, ground, GeoGeometry.DISC_R, how);
    }

    enum How { UP, OVER, RIDDEN }

    static final class Rise extends GeoMoves.Heave {
        final BlockPos ground;
        final List<BlockPos> cells = new ArrayList<>();
        final How how;
        final double r;
        final Direction way;
        final BlockState block;
        final Vec3 top;
        private final boolean small;
        private Pits.Pit pit;
        private Slab slab;
        private final List<LivingEntity> on = new ArrayList<>();
        private double height, turn;
        private int falls = -1, turns = -1;
        private double from;

        Rise(ServerPlayer p, BlockPos ground, double r, How how) {
            super(p);
            this.ground = ground; this.r = r; this.how = how;
            small = r < 2;
            way = GeoMoves.way(GeoMoves.forward(p));
            boolean metal = GeoMoves.has(p, GeoNodes.METAL);
            for (BlockPos c : GeoGeometry.disc(ground, r)) { BlockPos t = Pits.top(level, c, 1, metal); if (t != null && !Pits.taken(level, t)) cells.add(t); }
            block = level.getBlockState(ground);
            top = Vec3.atBottomCenterOf(ground.above());
            GeoMoves.pose(p, ArmPose.EARTH_STOMP, 12);
            GeoMoves.show(p, Piece.EARTH_MOUNTAIN_MARK, top, top.add(0, 1, 0), r, null, block);
            GeoMoves.sound(p, top, SoundEvents.WARDEN_DIG, 1.5F, .6F);
            CameraShakePayload.sendAround(level, top, 24, .2F, warn());
        }
        private int warn() { return small ? 6 : GeoGeometry.MOUNTAIN_WARN; }
        private double most() { return how == How.RIDDEN ? Math.clamp(p.getY() - top.y - .2, 2, 14) : how == How.OVER ? 4 : small ? 4 : GeoGeometry.HEIGHT; }

        @Override protected boolean tick() {
            int up = age - warn();
            if (up < 0) return true;
            if (up == 0) { tear(); return slab != null; }
            if (falls >= 0) return fall();
            if (turns >= 0) return topple();
            double most = from > 0 ? from : (from = most());
            height = most * GeoGeometry.climb(up, GeoGeometry.RISES);
            carry();
            if (up % 8 == 0) GeoMoves.pose(p, ArmPose.EARTH_HEAVE, 12);
            if (up < GeoGeometry.RISES) return true;
            if (up == GeoGeometry.RISES && how == How.OVER || GeoMoves.has(p, GeoNodes.LANDSLIDE) && how == How.UP && !small && ready(up)) { turns = 0; GeoMoves.pose(p, ArmPose.EARTH_SHOVE, 14); return true; }
            if (ready(up)) { falls = 0; from = height; GeoMoves.pose(p, ArmPose.EARTH_SLAM, 12); }
            return true;
        }
        /** Held up for as long as the key is; otherwise it comes down as soon as it has got there. */
        private boolean ready(int up) { return small || how == How.RIDDEN || !held(GeoMoves.Move.MOUNTAIN) || up >= GeoGeometry.RISES + GeoGeometry.HOLDS; }

        private void tear() {
            if (cells.isEmpty()) return;
            slab = Slab.of(level, cells, 2);
            pit = Pits.open(p, cells, 2, 1);
            if (pit != null) pit.kept = true;
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(top, top).inflate(r + .5, 1.5, r + .5), t -> t.isAlive() && !t.isPassenger() && t.position().subtract(top).horizontalDistance() <= r + .3)) {
                if (Casts.boss(t)) { StyleHits.hurt(p, t, GeoMoves.damage(p, GeoGeometry.MOUNTAIN)); continue; }
                DensityService.release(t);
                on.add(t);
                Pits.safe(t);
            }
            if (how == How.RIDDEN && !on.contains(p)) on.add(p);
            GeoMoves.show(p, Piece.EARTH_MOUNTAIN, top, top.add(0, 1, 0), r, null, block);
            GeoMoves.dust(level, block, top, 40, r * .6);
            GeoMoves.sound(p, top, SoundEvents.GENERIC_EXPLODE.value(), 1, .5F);
            GeoMoves.sound(p, top, SoundEvents.DEEPSLATE_BREAK, 1.6F, .5F);
        }
        private void carry() {
            slab.place(top.add(0, height - slab.half, 0));
            for (LivingEntity t : on) if (t.isAlive()) {
                // On top of it, and free to run off the edge.
                if (t.position().subtract(top).horizontalDistance() > r + .8) continue;
                double y = top.y + height + .02;
                if (how == How.RIDDEN && t == p && p.getY() > y) { StyleMotion.push(p, p.getDeltaMovement().multiply(.5, 0, .5)); continue; }
                Earthworks.carry(t, new Vec3(t.getX(), y, t.getZ()));
                t.setDeltaMovement(t.getDeltaMovement().multiply(.5, 0, .5));
                t.resetFallDistance();
            }
            on.removeIf(t -> !t.isAlive() || t.position().subtract(top).horizontalDistance() > r + .8);
        }
        /** Over it goes: what was on top is underneath. With Landslide it only tips, and they all go off the low side. */
        private boolean topple() {
            boolean slide = how != How.OVER;
            int ticks = slide ? 7 : GeoGeometry.TURNS;
            turns++;
            turn = (slide ? 48 : 180) * GeoGeometry.climb(turns, ticks);
            Vec3 dir = Vec3.atLowerCornerOf(way.getNormal());
            slab.place(top.add(0, height - slab.half + (slide ? 0 : Math.sin(Math.toRadians(turn)) * r * .5), 0), way.toYRot(), (float) turn);
            for (LivingEntity t : on) if (t.isAlive() && (t != p || !slide)) {
                if (slide) {
                    if (turns < 3) continue;
                    if (turns == 3 && StyleHits.hostile(p, t)) { StyleHits.hurt(p, t, GeoMoves.damage(p, GeoGeometry.MOUNTAIN * .5)); Casts.hurl(p, t, dir.scale(1.5).add(0, .12, 0), GeoMoves.damage(p, 5)); }
                } else if (turn > 80) {
                    // Off the top and under it, coming down.
                    Earthworks.carry(t, new Vec3(top.x + (t.getX() - top.x) * .9, top.y + Math.max(0, height - 2 - turns * .15), top.z + (t.getZ() - top.z) * .9));
                    t.setDeltaMovement(Vec3.ZERO); t.resetFallDistance();
                } else Earthworks.carry(t, new Vec3(t.getX(), top.y + height + .1, t.getZ()));
            }
            if (turns < ticks) return true;
            if (slide) on.clear();
            falls = 0; from = height;
            GeoMoves.pose(p, ArmPose.EARTH_SLAM, 12);
            return true;
        }
        private boolean fall() {
            falls++;
            double k = Math.min(1, falls / (double) GeoGeometry.DROPS);
            height = from * (1 - k * k);
            boolean under = how == How.OVER;
            // Tipped, it levels itself on the way down.
            if (turn > 0 && !under) turn *= .5;
            slab.place(top.add(0, height - slab.half, 0), way.toYRot(), (float) turn);
            for (LivingEntity t : on) if (t.isAlive()) { Earthworks.carry(t, new Vec3(t.getX(), top.y + (under ? 0 : height), t.getZ())); t.resetFallDistance(); }
            if (falls < GeoGeometry.DROPS) return true;
            slam(under);
            return false;
        }
        private void slam(boolean under) {
            Set<UUID> hit = new HashSet<>();
            if (pit != null) { pit.after = null; Pits.shut(pit, Pits.How.HARD, 1); }
            double hard = GeoGeometry.MOUNTAIN * (small ? .7 : 1) * (under ? 1.2 : 1);
            for (LivingEntity t : on) if (t.isAlive()) {
                hit.add(t.getUUID());
                if (!StyleHits.hostile(p, t)) { t.resetFallDistance(); if (t == p) StyleMotion.cushion(p, 40); continue; }
                StyleHits.hurt(p, t, GeoMoves.damage(p, hard));
                if (under) GeoMoves.after(p, 3, () -> { if (t.isAlive()) { Pits.unsafe(t); DensityService.embed(t, p, 40, false, GeoGeometry.CHIN_DEPTH); } });
                else StyleHits.shove(t, new Vec3(0, .35, 0));
            }
            for (LivingEntity t : StyleHits.foes(p, top, r + 2.5)) if (hit.add(t.getUUID()) && !DensityService.embedded(t)) {
                StyleHits.hurt(p, t, GeoMoves.damage(p, how == How.RIDDEN ? 7 : 4));
                if (!Casts.boss(t)) StyleHits.away(t, top, GeoMoves.forward(p), .8, .35);
            }
            GeoMoves.show(p, Piece.EARTH_MOUNTAIN_SLAM, top, top.add(0, 1, 0), r, null, block);
            GeoMoves.dust(level, block, top, small ? 20 : 60, r * .6);
            GeoMoves.sound(p, top, SoundEvents.GENERIC_EXPLODE.value(), small ? .8F : 1.4F, .5F);
            GeoMoves.sound(p, top, SoundEvents.ANVIL_LAND, 1, .4F);
            CameraShakePayload.sendAround(level, top, small ? 16 : 40, small ? .4F : .8F, 12);
            DensityService.bankEarth(p, slab.size());
        }
        @Override protected void end() {
            if (slab == null) return;
            slab.discard();
            if (pit != null && pit.kept) { pit.kept = false; Pits.shut(pit, Pits.How.ITSELF, 1); for (LivingEntity t : on) if (t.isAlive() && t.getY() < top.y + 1) Earthworks.carry(t, new Vec3(t.getX(), top.y + .02, t.getZ())); }
        }
    }
    private static boolean raise(ServerPlayer p, BlockPos ground, double r, How how) {
        if (Casts.running(p, Rise.class) != null) return false;
        Rise rise = new Rise(p, ground, r, how);
        if (rise.cells.isEmpty()) return GeoMoves.refuse(p, "density.heroesevolved.no_earth_there");
        Casts.start(rise);
        return true;
    }

    // ---- The crack

    /** It runs on ahead of them, opening as it goes; a Fault Line's turns for their other holes, joins them up and throws whoever is on it. */
    static final class Crack extends GeoMoves.Heave {
        private Vec3 at, dir;
        private double gone;
        private final double length;
        private final boolean fault;
        private Pits.Pit pit;
        private final Set<UUID> hit = new HashSet<>();
        Crack(ServerPlayer p, double length, boolean fault) {
            super(p);
            this.length = length; this.fault = fault;
            dir = GeoMoves.forward(p);
            at = p.position().add(dir.scale(1.6));
        }
        @Override protected boolean tick() {
            if (age < 4) return true;
            for (double step = 0; step < GeoGeometry.CRACK_SPEED && gone < length; step += .5) {
                if (fault) steer();
                at = at.add(dir.scale(.5));
                gone += .5;
                BlockPos under = Pits.top(level, BlockPos.containing(at.x, at.y - .5, at.z), 2, GeoMoves.has(p, GeoNodes.METAL));
                if (under == null) return false;
                at = new Vec3(at.x, under.getY() + 1, at.z);
                if (fault) for (Pits.Pit other : Pits.open(p)) if (other != pit && !other.kept && other.away(at) < 1.4) {
                    if (pit == null || !pit.open()) { pit = other; } else Pits.join(pit, other);
                }
                if (pit == null) pit = Pits.open(p, List.of(under), 1, 2); else Pits.more(pit, under);
                for (LivingEntity t : StyleHits.foes(p, at, 1.4)) if (hit.add(t.getUUID())) {
                    StyleHits.hurt(p, t, GeoMoves.damage(p, fault ? 5 : 4));
                    if (fault && !Casts.boss(t) && !DensityService.embedded(t)) StyleHits.shove(t, new Vec3(0, .75, 0));
                }
            }
            BlockState ground = pit == null || pit.cells.isEmpty() ? null : pit.was.get(pit.cells.get(pit.cells.size() - 1));
            GeoMoves.dust(level, ground, at.add(0, .2, 0), 6, .4);
            GeoMoves.sound(p, at, SoundEvents.DEEPSLATE_BREAK, 1, .5F);
            if (age % 3 == 0) CameraShakePayload.sendAround(level, at, 10, .2F, 4);
            return gone < length;
        }
        private void steer() {
            Pits.Pit to = null; double near = 9;
            for (Pits.Pit k : Pits.open(p)) if (k != pit && !k.kept) {
                Vec3 way = k.middle().subtract(at).multiply(1, 0, 1);
                if (way.length() < near && way.normalize().dot(dir) > .35) { near = way.length(); to = k; }
            }
            if (to == null) return;
            Vec3 way = to.middle().subtract(at).multiply(1, 0, 1);
            if (way.lengthSqr() > .3) dir = dir.scale(.72).add(way.normalize().scale(.28)).normalize();
        }
    }
    static boolean crack(ServerPlayer p, double length, boolean fault) {
        if (DensityService.footing(p) == null) return GeoMoves.refuse(p, "density.heroesevolved.need_ground");
        GeoMoves.pose(p, fault ? ArmPose.EARTH_SLAM : ArmPose.EARTH_STOMP, 14);
        GeoMoves.sound(p, p.position(), SoundEvents.WARDEN_DIG, 1.2F, .6F);
        Casts.start(new Crack(p, length, fault));
        return true;
    }
}
