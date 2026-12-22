package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entropy.EntropyService.Look;
import com.jayptucker.heroesevolved.entropy.EntropyService.Move;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** Old Ground: the touch put into the ground, for whoever stands on it. */
final class OldGround {
    private OldGround() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> { pose(p, ArmPose.ENT_PALM_DOWN, 18); Casts.start(new Palm(p)); yield true; }
            case AIR -> { pose(p, ArmPose.ENT_CAVE, STOMP_MOST); StyleMotion.push(p, new Vec3(0, -1.2, 0)); StyleMotion.cushion(p, STOMP_MOST + 10); Casts.start(new Dive(p)); yield true; }
            case SPRINT -> steps(p);
            case SNEAK -> wall(p);
            case DODGE -> spot(p);
        };
    }

    /** A fan of it, ten blocks long; still down when the edge has gone, a ring round you that keeps growing. */
    static final class Palm extends Casts.Cast {
        private Surfaces.Patch ring; private double was;
        Palm(ServerPlayer p) { super(p, NewPowers.ENTROPY); }
        @Override protected boolean tick() {
            if (age == PALM_DOWN) {
                if (!p.onGround()) return false;
                sound(p, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .5F);
            }
            // Held is asked a moment after the palm is down, and then it is a ring and not a fan.
            if (age == Press.HOLD + 1) {
                if (Press.held(p, Move.GROUND.key)) { if (!pay(p, 2)) return false; flag(p, KNEELING, true); }
                else { if (pay(p, 2)) fan(); return false; }
            }
            if (age <= Press.HOLD + 1) return true;
            int t = age - Press.HOLD - 1;
            if (t % 10 == 1) pose(p, ArmPose.ENT_KNEEL, 14);
            double r = ring(t);
            if (t % 3 == 1 && r > was) {
                Map<BlockPos, Integer> cells = new HashMap<>();
                int far = (int) Math.ceil(r);
                for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > r || d <= was - .01 && was > 0) continue;
                    BlockPos top = surface(level, p.getBlockX() + x, p.getY(), p.getBlockZ() + z, 2, 3);
                    if (top != null) cells.put(top, (int) Math.max(0, (d - was) * 3));
                }
                if (ring == null) ring = Surfaces.lay(p, p.position(), cells, GROUND); else Surfaces.grow(ring, p.position(), cells);
                was = r;
            }
            if (t % 8 == 0) sound(p, p.position(), SoundEvents.ROOTED_DIRT_STEP, .8F, .5F);
            StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
            return Press.held(p, Move.GROUND.key) && t < RING_MOST && OverexertionService.drain(p, .35);
        }
        private void fan() {
            Vec3 way = StyleHits.level(p), at = p.position();
            Map<BlockPos, Integer> cells = new HashMap<>();
            for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) {
                Vec3 off = new Vec3(p.getBlockX() + x + .5 - at.x, 0, p.getBlockZ() + z + .5 - at.z);
                if (!EntropyGeometry.fan(off, way)) continue;
                BlockPos top = surface(level, p.getBlockX() + x, at.y, p.getBlockZ() + z, 3, 4);
                if (top != null) cells.put(top, fanAt(Math.max(0, off.length())));
            }
            Surfaces.lay(p, at.add(way.scale(.6)), cells, GROUND, has(p, "keeps_going"));
            show(p, Piece.ENT_PRINT, at.add(way.scale(.6)).add(0, .02, 0), at.add(way.scale(.6)).add(0, 1, 0), 1.6, null);
            sound(p, at, SoundEvents.GRAVEL_BREAK, 1, .5F);
        }
        @Override protected void end() { flag(p, KNEELING, false); }
    }

    /** Both hands through it: the ground caves in two blocks deep where you land. */
    static final class Dive extends Casts.Cast {
        Dive(ServerPlayer p) { super(p, NewPowers.ENTROPY); }
        @Override protected boolean tick() {
            if (!p.onGround() && !p.isInWater()) { if (p.getDeltaMovement().y > -1.1) StyleMotion.push(p, new Vec3(p.getDeltaMovement().x, -1.2, p.getDeltaMovement().z)); return age < STOMP_MOST; }
            if (!pay(p, 2)) return false;
            Vec3 at = p.position().add(StyleHits.level(p).scale(1.6));
            pose(p, ArmPose.ENT_PALM_DOWN, 12);
            shake(p, at, 14, .6F, 12);
            sound(p, at, SoundEvents.MACE_SMASH_GROUND, .9F, .5F);
            for (LivingEntity t : StyleHits.foes(p, at, CAVE + 1.2)) if (Places.ages(p, t)) { Places.ripen(p, t, Place.LEGS); StyleHits.hurt(p, t, (float) damage(p, 5)); }
            Surfaces.cave(p, at, CAVE, 2, 3);
            return false;
        }
    }

    /** Every footprint goes on rotting behind you; from Level 20 the ground ahead wears flat as well. */
    private static boolean steps(ServerPlayer p) {
        if (!pay(p, 2)) return false;
        pose(p, ArmPose.ENT_STRIDE, 14);
        Casts.stop(p, GroundSteps.class);
        Casts.start(new GroundSteps(p));
        if (level(p) >= 20) { Surfaces.road(p, p.position(), StyleHits.level(p)); say(p, "entropy.heroesevolved.road"); }
        sound(p, p.position(), SoundEvents.ROOTED_DIRT_BREAK, 1, .6F);
        return true;
    }

    /** A hand on the wall opens a way through; on the floor, it lets you down to the room below. Both shut behind you. */
    private static boolean wall(ServerPlayer p) {
        if (p.getXRot() > 55) return down(p);
        BlockHitResult on = Handprint.wall(p);
        if (on == null || on.getDirection().getAxis() == Direction.Axis.Y) { say(p, "entropy.heroesevolved.no_wall"); return false; }
        Vec3 way = Vec3.atLowerCornerOf(on.getDirection().getOpposite().getNormal());
        List<BlockPos> hole = Surfaces.hole(p, new Vec3(p.getX(), Math.floor(p.getY() + .01), p.getZ()), way, REACH + 1, 3, s -> true);
        if (hole.isEmpty()) { say(p, "entropy.heroesevolved.too_thick"); return false; }
        if (!pay(p, 2)) return false;
        pose(p, ArmPose.ENT_WALL, 22);
        Vec3 at = on.getLocation();
        later(p, PRINT_LANDS, () -> { show(p, Piece.ENT_PRINT, at, at.subtract(way), 1.2, null); Surfaces.crumble(p, at, hole, 12, WALL_BACK, Kind.FALL); });
        return true;
    }

    /** Fall Through: crouched, a hand on the floor. */
    private static boolean down(ServerPlayer p) {
        BlockPos under = Surfaces.under(p);
        int deep = -1;
        for (int y = 0; y < 4; y++) if (p.level().getBlockState(under.below(y)).getCollisionShape(p.level(), under.below(y)).isEmpty()) { deep = y; break; }
        Set<BlockPos> cells = new LinkedHashSet<>();
        boolean goes = deep > 0;
        double half = .32;
        for (int y = 0; y < deep && goes; y++) for (double x : new double[]{-half, half}) for (double z : new double[]{-half, half}) {
            BlockPos c = BlockPos.containing(p.getX() + x, under.getY() - y, p.getZ() + z);
            if (p.level().getBlockState(c).getCollisionShape(p.level(), c).isEmpty()) continue;
            goes &= Surfaces.ages(p, p.serverLevel(), c);
            cells.add(c.immutable());
        }
        // Somewhere to come out: a room, not a crack.
        if (!goes || !p.level().getBlockState(under.below(deep + 1)).getCollisionShape(p.level(), under.below(deep + 1)).isEmpty()) { say(p, "entropy.heroesevolved.no_room"); return false; }
        if (!pay(p, 2)) return false;
        pose(p, ArmPose.ENT_PALM_DOWN, 20);
        int thick = deep;
        later(p, PALM_DOWN, () -> {
            show(p, Piece.ENT_POWDER, p.position(), p.position().add(0, 1, 0), 1, null);
            Surfaces.crumble(p, p.position(), cells, 6, 40, Kind.FALL);
        });
        // Gently: carried down by what is falling with them.
        each(p, 60, age -> { if (age > PALM_DOWN + 5 && !p.onGround()) { StyleMotion.cushion(p, 10); p.resetFallDistance(); if (p.getDeltaMovement().y < -.22) StyleMotion.push(p, new Vec3(p.getDeltaMovement().x * .5, -.22, p.getDeltaMovement().z * .5)); } });
        return thick > 0;
    }

    /** The spot the attacker is standing on: its knees go first. */
    private static boolean spot(ServerPlayer p) {
        LivingEntity foe = Press.evaded(p);
        if (foe == null || foe.distanceTo(p) > 10) { foe = StyleHits.aimed(p, 10, 1); }
        if (foe == null) { pose(p, ArmPose.ENT_PALM_DOWN, 18); Casts.start(new Palm(p)); return true; }
        if (!pay(p, 2)) return false;
        LivingEntity t = foe;
        pose(p, ArmPose.ENT_POINT, 14);
        Vec3 at = t.position();
        Map<BlockPos, Integer> cells = new HashMap<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { BlockPos top = surface(p.serverLevel(), t.getBlockX() + x, at.y, t.getBlockZ() + z, 1, 3); if (top != null) cells.put(top, 1 + Math.abs(x) + Math.abs(z)); }
        Surfaces.lay(p, at, cells, GROUND);
        later(p, 5, () -> { if (t.isAlive() && Places.ages(p, t) && t.position().distanceToSqr(at) < 6) { Places.ripen(p, t, Place.LEGS); sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1, .5F); } });
        return true;
    }

}
