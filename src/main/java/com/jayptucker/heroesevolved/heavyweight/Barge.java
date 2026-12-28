package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** Barge: shoulder first, and whatever is in front goes with you. A wall is as thick as you are heavy. */
final class Barge {
    static final double DRAIN = 3;
    private Barge() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Charge.class) != null) return false;
        switch (how) {
            case SNEAK -> { return push(p); }
            case DODGE -> { return under(p); }
            default -> Casts.start(new Charge(p, how));
        }
        return true;
    }

    /** In under the arm that swung, up with whoever it belongs to, and back into their friends. */
    private static boolean under(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null) foe = StyleHits.aimed(p, 4, 1.6);
        if (foe != null && Load.refuses(p, foe, false) == null && !Casts.boss(foe) && Load.fits(p, Weighing.of(foe))) {
            pose(p, ArmPose.HEAVY_UNDER_ARM, 8);
            Load.take(p, foe, false);
            strike(p, foe, damage(p, 3), new Vec3(0, 1, 0), 1);
        }
        Casts.start(new Charge(p, Press.DODGE));
        return true;
    }

    static final class Charge extends Casts.Cast {
        private final Press how;
        private final double range, startY;
        private final int waits;
        private Vec3 dir, last;
        private double gone;
        private int still;
        private boolean on;
        private LivingEntity ram;
        private final Set<UUID> hit = new HashSet<>();
        /** The depths, along the way they are going, at which something solid was in the way. */
        private final TreeSet<Integer> walls = new TreeSet<>();
        private final List<Vec3> went = new ArrayList<>();

        Charge(ServerPlayer p, Press how) {
            super(p, NewPowers.HEAVYWEIGHT);
            this.how = how;
            range = how == Press.SPRINT ? BARGE_RANGE * 2 : BARGE_RANGE;
            waits = how == Press.TAP ? 2 : 0;
            startY = p.getY();
            Vec3 look = p.getLookAngle();
            dir = how == Press.AIR ? new Vec3(look.x, Math.min(-.38, look.y), look.z).normalize() : StyleHits.level(p);
        }
        private double weight() { return Load.weight(p) + (has(p, "downhill") ? Math.floor(Math.max(0, startY - p.getY()) / 4) : 0); }

        @Override protected boolean tick() {
            if (age == 1) {
                flag(p, BARGE, true);
                pose(p, ArmPose.HEAVY_BARGE, BARGE_LONGEST + 12);
                sound(p, p.position(), cue(PowerCue.DODGE), 1, .75F);
                show(p, Piece.HEAVY_STACK, p.position(), p.position().add(dir), -1, p, (int) Math.max(1, Math.min(9, weight())));
            }
            if (age <= waits) { p.setDeltaMovement(p.getDeltaMovement().multiply(.2, 1, .2)); return true; }
            Vec3 now = p.position();
            if (last != null) {
                gone += now.subtract(last).horizontalDistance();
                // A player's own game moves them, and its word takes a few ticks to come back: only standing still for longer than that is being stopped.
                still = now.distanceTo(last) < .12 ? still + 1 : 0;
                if (still > (gone > 1 ? 4 : 12)) { stopped(null); return false; }
            }
            last = now;
            if (went.isEmpty() || went.getLast().distanceTo(now) > .9) { went.add(now); if (has(p, "make_way")) Road.lay(p, now, dir, went.size()); }
            boolean held = how != Press.AIR && Press.held(p, Move.BARGE.key);
            if (how == Press.AIR && p.onGround() && age > 2) {
                ComeDown.land(p, now, startY - now.y, 5, 2.8, hit);
                return false;
            }
            if (gone >= range) {
                if (!held || age > BARGE_LONGEST) { stopped(null); return false; }
                if (!on) { on = true; }
                if (age % 5 == 0 && !OverexertionService.drain(p, DRAIN / 4)) { stopped(null); return false; }
            }
            if (how != Press.AIR) turn();
            double speed = (on ? .62 : BARGE_SPEED) * (how == Press.AIR ? 1.35 : 1);
            if (!clear(speed)) { stopped(now.add(dir)); return false; }
            bodies(speed);
            Vec3 v = dir.scale(speed);
            boolean step = has(p, "step_up") || on;
            StyleMotion.push(p, how == Press.AIR ? v : new Vec3(v.x, p.onGround() ? step && ledge() ? .43 : -.08 : p.getDeltaMovement().y, v.z));
            p.resetFallDistance();
            if (age % 5 == 0) { sound(p, now, cue(PowerCue.STRIKE), .6F, .7F); shake(p, now, 7, .22F, 4); }
            return age < BARGE_LONGEST + 20;
        }
        /** Slow to turn: a few degrees a tick, fewer with every weight. */
        private void turn() {
            Vec3 want = StyleHits.level(p);
            double most = Math.toRadians(Math.max(1.2, (on ? 4.5 : 2.5) - .3 * Burden.slows(p)));
            double a = Math.atan2(dir.z, dir.x), b = Math.atan2(want.z, want.x), d = Math.IEEEremainder(b - a, Math.PI * 2);
            a += Math.clamp(d, -most, most);
            dir = new Vec3(Math.cos(a), 0, Math.sin(a));
        }
        private boolean ledge() {
            AABB next = p.getBoundingBox().move(dir.scale(.7));
            return !level.noBlockCollision(p, next) && level.noBlockCollision(p, next.move(0, 1.05, 0));
        }

        /** Breaks what stands in the way of the next step; false when it is more wall than they weigh. */
        private boolean clear(double speed) {
            AABB next = p.getBoundingBox().move(dir.x * (speed + .35), how == Press.AIR ? 0 : .06, dir.z * (speed + .35)).inflate(.14, 0, .14);
            List<BlockPos> cells = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(next.minX, next.minY + .02, next.minZ), BlockPos.containing(next.maxX, next.maxY + (p.getPassengers().isEmpty() ? 0 : .6), next.maxZ))) {
                BlockState state = level.getBlockState(at);
                if (state.getCollisionShape(level, at).isEmpty()) continue;
                // One block up is a step, not a wall, when the way over it is open.
                if (at.getY() == BlockPos.containing(p.position().add(0, .05, 0)).getY() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
                        && level.getBlockState(at.above(2)).getCollisionShape(level, at.above(2)).isEmpty() && (has(p, "step_up") || on)) continue;
                cells.add(at.immutable());
            }
            if (cells.isEmpty()) return true;
            int deep = 1 + (int) Math.min(12, weight());
            for (BlockPos at : cells) {
                if (!Ground.comesUp(p, level, at, false) || level.getBlockState(at).getDestroySpeed(level, at) > 4 + weight() * 3) {
                    if (PlayerBuilt.is(level, at)) say(p, "heavyweight.heroesevolved.built");
                    return false;
                }
                walls.add((int) Math.floor(Vec3.atCenterOf(at).dot(dir)));
            }
            if (walls.size() > deep) return false;
            BlockState of = level.getBlockState(cells.get(cells.size() / 2));
            Vec3 mid = p.position().add(dir.scale(1.1)).add(0, 1.1, 0);
            Ground.Hole hole = Ground.take(p, level, cells);
            if (hole == null) return false;
            hole.close(GROUND_BACK);
            // In a story's place the wall is a copy: it is drawn breaking, and they are through it.
            if (Ground.copied(level, cells.get(0))) StyleHits.blink(p, p.position().add(dir.scale(speed + 1.2)));
            show(p, Piece.HEAVY_BREACH, mid, mid.add(dir), 1.5, null, Block.getId(of));
            sound(p, mid, of.getSoundType().getBreakSound(), 1.3F, .7F);
            thud(p, mid, weight());
            shake(p, mid, 12, .5F, 6);
            if (ram != null && ram.isAlive()) strike(p, ram, damage(p, 4, weight()), dir, weight());
            return true;
        }

        private void bodies(double speed) {
            for (LivingEntity t : foes(p, p.position().add(dir.scale(1.1)).add(0, 1, 0), 2.2)) {
                Vec3 to = t.position().subtract(p.position());
                double ahead = to.dot(dir), side = to.x * -dir.z + to.z * dir.x;
                if (ahead < -.2 || ahead > 2.3 + t.getBbWidth() / 2 || Math.abs(side) > BARGE_WIDTH + t.getBbWidth() / 2) continue;
                if (hit.add(t.getUUID())) {
                    strike(p, t, damage(p, 5, weight()), dir, weight() + 1);
                    if (t.isBlocking() && t instanceof ServerPlayer other) other.disableShield();
                    if (Casts.boss(t)) { stopped(t.position()); continue; }
                    if (ram == null) { ram = t; sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F); continue; }
                    // The first goes along; the rest are knocked out of the way.
                    Vec3 out = new Vec3(-dir.z, 0, dir.x).scale(side >= 0 ? .75 : -.75).add(dir.scale(.4));
                    Casts.hurl(p, t, out.scale(shove(weight())).add(0, .3, 0), damage(p, 2, weight()));
                }
            }
            if (ram != null && ram.isAlive()) {
                Vec3 want = p.position().add(dir.scale(1.05 + ram.getBbWidth() / 2)).subtract(ram.position());
                StyleMotion.push(ram, dir.scale(speed).add(want.scale(.4)).multiply(1, how == Press.AIR ? 1 : 0, 1).add(0, how == Press.AIR ? 0 : .02, 0));
            }
        }
        /** The end of it: against something that didn't give, or because they stopped. */
        private void stopped(Vec3 wall) {
            pose(p, ArmPose.HEAVY_BARGE_END, 16);
            Throws.Flight met = has(p, "meet_it_there") ? Throws.near(p, p.position().add(0, 1, 0), 4) : null;
            double weight = weight() + (met == null ? 0 : 2 * met.h.weight());
            if (met != null) met.met();
            if (ram != null && ram.isAlive()) {
                if (wall != null) { strike(p, ram, damage(p, 5, weight), dir, weight + 1); OneMore.down(p, ram, 25); }
                else Casts.hurl(p, ram, dir.scale(1.1 * shove(weight)).add(0, .34, 0), damage(p, 3, weight));
            }
            if (wall != null) {
                show(p, Piece.HEAVY_KNOCK, p.position().add(dir.scale(1)).add(0, 1.1, 0), p.position().add(0, 1.1, 0), 1.2, null, (int) Math.min(9, weight + 1));
                thud(p, wall, weight + 1);
                shake(p, p.position(), 10, .6F, 7);
            }
            StyleMotion.push(p, dir.scale(wall == null ? .22 : -.18).add(0, 0, 0));
            if (has(p, "bring_the_house_down")) house();
        }
        /** In through one wall and out through another: everything between them comes down behind you. */
        private void house() {
            if (walls.isEmpty() || walls.last() - walls.first() < 3) return;
            Vec3 at = p.position();
            double back = at.dot(dir), a = walls.first(), b = walls.last();
            Vec3 in = at.add(dir.scale(a - back)), out = at.add(dir.scale(b - back)), mid = in.add(out).scale(.5);
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            List<BlockPos> cells = new ArrayList<>();
            int solid = 0, all = 0;
            int long_ = (int) Math.ceil((b - a) / 2) + 1;
            for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(mid).offset(-long_ - 5, 1, -long_ - 5), BlockPos.containing(mid).offset(long_ + 5, 10, long_ + 5))) {
                Vec3 off = Vec3.atCenterOf(cell).subtract(mid);
                if (Math.abs(off.dot(dir)) > long_ || Math.abs(off.dot(side)) > 5.5) continue;
                all++;
                if (level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()) continue;
                solid++;
                if (cells.size() < 260 && Ground.comesUp(p, level, cell, false)) cells.add(cell.immutable());
            }
            // A house is mostly air. A hill isn't one.
            if (cells.size() < 12 || solid > all * .45) return;
            BlockState of = level.getBlockState(cells.get(cells.size() / 2));
            Ground.Hole hole = Ground.take(p, level, cells);
            if (hole == null) return;
            hole.close(GROUND_BACK);
            for (int i = 0; i < 6; i++) {
                BlockPos cell = cells.get(Math.floorMod(i * 47 + 5, cells.size()));
                show(p, Piece.HEAVY_BREACH, Vec3.atCenterOf(cell), Vec3.atCenterOf(cell).add(0, -1, 0), 2.4, null, Block.getId(of));
            }
            Vec3 floor = Ground.floor(level, mid.add(0, 1, 0), 4);
            dent(p, floor, Math.min(8, long_ + 3), weight() + 3);
            sound(p, floor, cue(PowerCue.HEAVY), 1.6F, .8F);
            for (LivingEntity t : foes(p, mid.add(0, 1, 0), long_ + 5)) { strike(p, t, damage(p, 9, weight()), new Vec3(0, -1, 0), weight() + 3); OneMore.down(p, t, 40); }
        }
        @Override protected void end() { flag(p, BARGE, false); ArmPosePayload.clearIf(p, ArmPose.HEAVY_BARGE); }
    }

    // ---- Leaning on something until it goes

    private static boolean push(ServerPlayer p) {
        Vec3 eye = p.position().add(0, 1.1, 0), dir = StyleHits.level(p);
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(dir.scale(2.6)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) { say(p, "heavyweight.heroesevolved.no_wall"); return false; }
        BlockPos at = hit.getBlockPos();
        if (!Ground.comesUp(p, p.serverLevel(), at, false)) { say(p, PlayerBuilt.is(p.level(), at) ? "heavyweight.heroesevolved.built" : "heavyweight.heroesevolved.wont_move"); return false; }
        Direction way = Direction.getNearest(dir.x, 0, dir.z);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (age == 1) {
                    pose(p, ArmPose.HEAVY_PUSH, PUSHES + 6);
                    show(p, Piece.HEAVY_PALMS, hit.getLocation(), hit.getLocation().subtract(dir), 1, null);
                    sound(p, eye, cue(PowerCue.CHARGE), .8F, 1.1F);
                }
                p.setDeltaMovement(p.getDeltaMovement().multiply(.1, 1, .1));
                if (age % 4 == 0) shake(p, eye, 5, .2F, 4);
                if (age < PUSHES) return true;
                Topple.start(p, at, way);
                pose(p, ArmPose.HEAVY_SHOVE, 14);
                return false;
            }
        });
        return true;
    }

    /** A wall, a tree or a gate going over in one piece, from its foot, onto whoever is behind it. */
    static final class Topple extends Casts.Cast {
        private final HeftEntity thing;
        private final HeftShape shape;
        private final Vec3 foot, way;
        private final double tall, wide;
        private final BlockState of;
        private Topple(ServerPlayer p, HeftEntity thing, HeftShape shape, Vec3 foot, Vec3 way, double tall, double wide) {
            super(p, NewPowers.HEAVYWEIGHT); this.thing = thing; this.shape = shape; this.foot = foot; this.way = way; this.tall = tall; this.wide = wide; of = shape.first();
        }
        static void start(ServerPlayer p, BlockPos at, Direction way) {
            ServerLevel level = p.serverLevel();
            List<BlockPos> cells = Ground.tree(p, level, at);
            boolean tree = !cells.isEmpty();
            if (!tree) {
                // The piece of wall they are leaning on: three across and up to four high, as deep as it takes to go over.
                cells = new ArrayList<>();
                Direction side = way.getClockWise();
                int base = at.getY();
                while (base > BlockPos.containing(p.position()).getY() && Ground.comesUp(p, level, at.atY(base - 1), false)) base--;
                for (int y = 0; y < 4; y++) for (int x = -1; x <= 1; x++) for (int z = 0; z < 2; z++) {
                    BlockPos cell = at.atY(base + y).relative(side, x).relative(way, z);
                    if (Ground.comesUp(p, level, cell, false)) cells.add(cell); else if (z == 0) break;
                }
                // It is part of a hill, not a wall.
                if (cells.size() >= 23) { cells.removeIf(c -> Math.abs(c.get(way.getAxis()) - at.get(way.getAxis())) > 0); }
            }
            if (cells.isEmpty()) return;
            BlockPos by = cells.get(0);
            HeftShape shape = Ground.shape(level, cells, by, tree);
            shape = new HeftShape(shape.cells(), false);
            Ground.Hole hole = Ground.take(p, level, cells);
            if (hole == null) return;
            hole.close(GROUND_BACK);
            HeftEntity thing = new HeftEntity(ModEntities.HEFT.get(), level);
            thing.shape(shape);
            thing.mode(HeftEntity.TOPPLED);
            Vec3 foot = Vec3.atLowerCornerOf(by).add(tree ? .5 : shape.middle().x, 0, tree ? .5 : shape.middle().z);
            thing.setPos(foot);
            thing.setYRot(way.toYRot());
            level.addFreshEntity(thing);
            double tall = shape.size(Direction.Axis.Y), wide = tree ? 2.2 : 2;
            Casts.start(new Topple(p, thing, shape, foot, Vec3.atLowerCornerOf(way.getNormal()), tall, wide));
            StyleHits.sound(p, foot, tree ? SoundEvents.WOOD_BREAK : shape.first().getSoundType().getBreakSound(), 1.3F, .5F);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age < TOPPLES) return true;
            if (age == TOPPLES) {
                double weight = Load.weight(p) + 3;
                for (LivingEntity t : foes(p, foot.add(way.scale(tall / 2)), tall / 2 + wide)) {
                    Vec3 off = t.position().subtract(foot);
                    double along = off.dot(way);
                    if (along < -.6 || along > tall + .8 || Math.abs(off.x * way.z - off.z * way.x) > wide) continue;
                    strike(p, t, damage(p, 8, weight), new Vec3(0, -1, 0), weight);
                    OneMore.down(p, t, 40);
                }
                for (double d = 1; d < tall; d += 2.5) dent(p, foot.add(way.scale(d)), 1.6, 3);
                show(p, Piece.HEAVY_BREACH, foot.add(way.scale(tall / 2)).add(0, .5, 0), foot.add(way.scale(tall / 2)).add(0, 1.5, 0), Math.min(3, tall / 2), null, Block.getId(of));
                thud(p, foot.add(way.scale(tall / 2)), weight + 1);
                shake(p, foot, 18, .7F, 9);
            }
            return age < TOPPLES + 14;
        }
        @Override protected void end() { thing.discard(); }
    }

    /** Make Way: the ground turned up on both sides of a barge, and whoever friendly runs between them runs faster. */
    static final class Road extends Casts.Cast {
        private final List<Vec3> points = new ArrayList<>();
        private Road(ServerPlayer p) { super(p, NewPowers.HEAVYWEIGHT); }
        static void lay(ServerPlayer p, Vec3 at, Vec3 dir, int n) {
            Road road = Casts.running(p, Road.class);
            if (road == null || n == 1) road = Casts.start(new Road(p));
            road.points.add(at);
            Vec3 side = new Vec3(-dir.z, 0, dir.x), floor = Ground.floor(p.serverLevel(), at.add(0, .3, 0), 2);
            if (n % 3 == 1) show(p, Piece.HEAVY_ROAD, floor, floor.add(dir.scale(3)), 2, null, 0);
            for (int s : new int[]{-2, 2}) {
                BlockPos foot = BlockPos.containing(floor.add(side.scale(s)).add(0, .1, 0));
                BlockState of = p.level().getBlockState(foot.below());
                // Never a copy of what hands couldn't get out: bedrock and barriers stay where they are.
                if (!of.isCollisionShapeFullBlock(p.level(), foot.below()) || p.level().getBlockEntity(foot.below()) != null
                        || of.getDestroySpeed(p.level(), foot.below()) < 0 || of.is(Weighing.NEVER_BLOCK)) continue;
                for (int y = 0; y < ROAD_HEIGHT; y++) TemporaryBlocks.place(p.serverLevel(), foot.above(y), of, ROAD_STAYS, p);
            }
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age % 10 == 0) for (LivingEntity f : Casts.friends(p, points.get(points.size() / 2), points.size() + 4, true))
                if (points.stream().anyMatch(at -> at.distanceTo(f.position()) < 1.9)) f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25, 1, false, false, true), p);
            return age < ROAD_STAYS;
        }
    }
}
