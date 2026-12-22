package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.*;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.*;

/**
 * The Runner: a stem as thick as you are that comes up underfoot and carries you along on its tip, where you look, twice
 * as fast as a sprint. It rides on {@link Soaring}'s keys, but it is never flight: the other end is always in the ground,
 * and a stem reaches only so far from where it last took root. It stays behind for anyone to run along. Also Dandelion.
 */
public final class Runner {
    public static final int LEVEL = 6, DANDELION = 10, BRIDGE = 20;
    private static final double RIDES = .32, POINT = .8;

    /** The stem: its path is where its tip has been. */
    public static final class Stem extends Plant {
        /** Growing under somebody's feet; and grown thick, with rails: a bridge. */
        boolean carries = true;
        Stem(ServerPlayer p, Vec3 at) { super(p, Kind.RUNNER, at, StyleHits.level(p)); path = new ArrayList<>(List.of(at)); growth = 1; }
        @Override double distance(Vec3 to) {
            double least = 1e9;
            for (Vec3 at : path) least = Math.min(least, at.distanceTo(to));
            return least;
        }
        @Override protected int stays() { return RUNNER_STAYS - RIPE; }
        @Override protected List<AABB> body() { return path.stream().map(at -> new AABB(at, at).inflate(.4, .3, .4)).toList(); }
        @Override protected void strike(Aim aim, double k) {}
    }

    private static final class Carry { final ServerPlayer p; Stem stem; double out; Vec3 rooted, last; int climb; Carry(ServerPlayer p) { this.p = p; } }
    private static final Map<UUID, Carry> CARRIES = new HashMap<>();
    private record Left(Stem stem, long until) {}
    private static final Map<UUID, Left> LEFT = new HashMap<>();
    private static final Map<UUID, Long> DRIFTS = new HashMap<>();

    private Runner() {}

    public static boolean started(ServerPlayer p) {
        if (Wild.wooden(p)) { say(p, "overgrowth.heroesevolved.wooden"); return false; }
        Vec3 foot = ground(p, p.position().add(0, .3, 0));
        if (p.getY() - foot.y > 3.5) { say(p, "overgrowth.heroesevolved.no_root"); return false; }
        Carry c = new Carry(p);
        c.rooted = c.last = foot;
        c.stem = Garden.plant(new Stem(p, foot));
        CARRIES.put(p.getUUID(), c);
        pose(p, ArmPose.OG_STEP_ON, 14);
        sound(p, foot, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, .8F);
        sound(p, foot, SoundEvents.VINE_PLACE, 1.4F, .6F);
        return true;
    }

    /** One tick of being carried; false once they are off it. */
    public static boolean ride(Soaring.Ride r) {
        ServerPlayer p = r.p;
        Carry c = CARRIES.get(p.getUUID());
        if (c == null || c.stem.isGone()) { Soaring.stop(p, false); return false; }
        if (r.descend() && r.age > 6) { off(p, c); return false; }
        if (r.age % 10 == 0 && !OverexertionService.drain(p, r.moving() ? 1 : .4)) { Soaring.stop(p, true); return false; }
        if (StyleMotion.dashing(p)) return true;
        Vec3 look = p.getLookAngle(), ahead = StyleHits.level(p), wish = ahead.scale(Math.max(0, r.forward())).add(StyleHits.right(ahead).scale(-r.strafe() * .6));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        Vec3 at = p.position();
        double floor = floor(p, at), next = wish.lengthSqr() > .01 ? floor(p, at.add(wish.scale(1.4))) : floor;
        boolean on = !Double.isNaN(floor) && at.y - floor < RIDES + .9;
        if (on && !p.level().getFluidState(net.minecraft.core.BlockPos.containing(at.x, floor - .3, at.z)).isEmpty()) on = false;
        double reach = runner(NewPowers.level(p, NewPowers.OVERGROWTH));
        // It takes root again wherever it touches ground.
        if (on) { if (c.out > 6) sound(p, at, SoundEvents.ROOTED_DIRT_PLACE, 1, .9F); c.out = 0; c.rooted = at; }
        boolean wall = wish.lengthSqr() > .01 && blocked(p, wish);
        double vy, speed = RUNNER_SPEED;
        if (wall) { vy = .46; speed = .16; c.climb = 6; }
        else if (c.climb > 0 && r.moving()) { c.climb--; vy = .3; }
        else {
            double best = Double.isNaN(floor) ? next : Double.isNaN(next) ? floor : Math.max(floor, next);
            // Along the ground where there is any; over a gap, where they look.
            if (!Double.isNaN(best) && look.y < .45) vy = Math.clamp((best + RIDES - at.y) * .4, -.5, .45);
            else vy = r.moving() ? Math.clamp(look.y, -.7, .55) * speed : 0;
        }
        if (!on && c.out >= reach) {
            say(p, "overgrowth.heroesevolved.end_of_it");
            Soaring.stop(p, true);
            return false;
        }
        Vec3 v = p.getDeltaMovement(), want = wish.scale(speed), eased = v.multiply(1, 0, 1).lerp(want, r.moving() ? .3 : .4);
        Soaring.go(r, new Vec3(eased.x, vy, eased.z));
        Vec3 tip = at.add(0, -.12, 0);
        double step = tip.distanceTo(c.last);
        if (step >= POINT) {
            if (!on) c.out += step;
            c.last = tip;
            c.stem.path.add(tip);
            c.stem.more(1);
            if (c.stem.path.size() % 4 == 0) sound(p, at, SoundEvents.VINE_STEP, .8F, .8F + p.getRandom().nextFloat() * .3F);
            if (c.stem.path.size() >= 110) c.stem = Garden.plant(new Stem(p, tip));
        }
        return true;
    }
    private static double floor(ServerPlayer p, Vec3 at) {
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(at.add(0, 1.3, 0), at.add(0, -2.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? Double.NaN : hit.getLocation().y;
    }
    private static boolean blocked(ServerPlayer p, Vec3 way) {
        for (double y : new double[]{.7, 1.5}) {
            Vec3 from = p.position().add(0, y, 0);
            if (p.serverLevel().clip(new ClipContext(from, from.add(way.normalize().scale(1.15)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) return true;
        }
        return false;
    }

    private static void off(ServerPlayer p, Carry c) {
        Soaring.stop(p, false);
        haul(p, p.getDeltaMovement().multiply(.8, 0, .8).add(0, .28, 0));
        if (NewPowers.level(p, NewPowers.OVERGROWTH) >= BRIDGE) LEFT.put(p.getUUID(), new Left(c.stem, p.level().getGameTime() + 14));
    }
    /** They are off it, however it happened. */
    public static void stopped(ServerPlayer p) {
        Carry c = CARRIES.remove(p.getUUID());
        if (c == null) return;
        c.stem.carries = false;
        if (c.stem.path.size() < 3) c.stem.wither(0);
    }

    // ---- Dandelion

    /** Their client says Jump is held as they fall. */
    public static void drift(ServerPlayer p, boolean on) {
        if (!on) { if (DRIFTS.remove(p.getUUID()) != null) flag(p, DRIFTING, false); return; }
        if (p.onGround() || p.isInWaterOrBubble() || p.isFallFlying() || p.getAbilities().flying || Wild.wooden(p) || !mayDrift(p)) return;
        boolean was = DRIFTS.put(p.getUUID(), p.level().getGameTime() + 9) != null;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0, false, false, false));
        p.resetFallDistance();
        if (was) return;
        flag(p, DRIFTING, true);
        pose(p, ArmPose.OG_DRIFT, 400);
        show(p, com.jayptucker.heroesevolved.styles.Piece.OG_DANDELION, p.position().add(0, 2.2, 0), p.position().add(0, 3.2, 0), 1, p);
        sound(p, p.position(), SoundEvents.AZALEA_LEAVES_PLACE, .8F, 1.7F);
    }
    static boolean dandelion(ServerPlayer p) { return NewPowers.wields(p, NewPowers.OVERGROWTH) && NewPowers.level(p, NewPowers.OVERGROWTH) >= DANDELION; }
    /** Their own, or a friend's within six blocks who is drifting too. */
    private static boolean mayDrift(ServerPlayer p) {
        if (dandelion(p)) return true;
        for (ServerPlayer f : p.serverLevel().players()) if (f != p && f.distanceToSqr(p) < 36 && DRIFTS.containsKey(f.getUUID()) && dandelion(f) && Garden.friend(f, p)) return true;
        return false;
    }

    static void tick(MinecraftServer server) {
        if (!LEFT.isEmpty()) for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            Left left = LEFT.get(p.getUUID());
            if (left == null) continue;
            if (left.stem.isGone() || !p.isShiftKeyDown() && p.level().getGameTime() > left.until - 12) LEFT.remove(p.getUUID());
            else if (p.level().getGameTime() >= left.until) { LEFT.remove(p.getUUID()); LivingBridge.grow(p, left.stem); }
        }
        if (!DRIFTS.isEmpty()) for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            Long until = DRIFTS.get(p.getUUID());
            if (until != null && (p.level().getGameTime() > until || p.onGround())) { DRIFTS.remove(p.getUUID()); flag(p, DRIFTING, false); pose(p, ArmPose.OG_LANDED, 10); }
        }
        LivingBridge.tick(server);
    }
    static void forget(ServerPlayer p) { CARRIES.remove(p.getUUID()); LEFT.remove(p.getUUID()); DRIFTS.remove(p.getUUID()); }
    static void clear() { CARRIES.clear(); LEFT.clear(); DRIFTS.clear(); LivingBridge.clear(); }
}
