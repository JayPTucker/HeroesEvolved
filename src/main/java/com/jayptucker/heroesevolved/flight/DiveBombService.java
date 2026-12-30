package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Meteor Drop: straight down, as hard as they were high. Held, the ring goes where they look until they let go. In a dive it's flat,
 * and they land running; flat out it's up, over and down; sneaking they pull out at the last moment and the wind of it knocks everybody
 * down; and after a dodge it's a stamp on somebody's head, and up again. Every landing has its ring on the ground before it.
 */
public final class DiveBombService {
    private static final int MOST = 90, AIM = 40;
    private static final Map<UUID, Cushion> CUSHIONED = new HashMap<>();
    private DiveBombService() {}

    public static boolean isDiving(ServerPlayer p) { return FlightMoves.body(p) instanceof Fall; }
    public static boolean isPlunging(ServerPlayer p) { return FlightMoves.body(p) instanceof Fall fall && fall.falling(); }
    public static boolean canStart(ServerPlayer p) {
        return PowerRules.canAct(p) && !p.isPassenger() && !p.isInWaterOrBubble() && !p.isFallFlying() && FlightMoves.free(p) && FlightService.isFlightAuthorized(p);
    }

    static boolean press(ServerPlayer p, Press how) {
        cushion(p, MOST + 40);
        switch (how) {
            case DODGE -> { LivingEntity t = FlightMoves.attacker(p, 6); if (t != null) return stamp(p, t); Casts.start(new Drop(p)); }
            case AIR -> Casts.start(new Low(p));
            case SPRINT -> Casts.start(new Over(p));
            case SNEAK -> { if (p.onGround()) return false; Casts.start(new Pull(p)); }
            default -> Casts.start(new Drop(p));
        }
        return true;
    }
    /** Straight down, for the tests and anyone who wants it done to somebody. */
    public static void start(ServerPlayer p) { if (canStart(p)) press(p, Press.TAP); }
    /** On the way down already: sneaking, they pull out of it. */
    static boolean again(ServerPlayer p) {
        if (!(FlightMoves.body(p) instanceof Fall fall) || fall instanceof Pull || !fall.falling() || !p.isShiftKeyDown()) return false;
        Casts.start(new Pull(p));
        return true;
    }

    /** Anything that ends with them on somebody. */
    abstract static class Fall extends FlightMoves.Body {
        /** Where it began, for how far it went. */
        final double top = p.getY();
        Fall(ServerPlayer p) { super(p); }
        abstract boolean falling();
        @Override boolean folded() { return falling(); }
        final void mark(Vec3 at, double radius) { if (age % 4 == 1) FlightMoves.mark(p, at, radius); }
        /** The ground or somebody between here and there, or null. */
        final Vec3 meets(Vec3 v) {
            Vec3 a = p.position().add(0, .4, 0), b = a.add(v);
            Vec3 met = null;
            for (double[] o : new double[][]{{0, 0}, {.27, .27}, {-.27, .27}, {.27, -.27}, {-.27, -.27}}) {
                Vec3 off = new Vec3(o[0], 0, o[1]);
                var hit = level.clip(new ClipContext(a.add(off), b.add(off).add(0, -.4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK && (met == null || hit.getLocation().distanceToSqr(a) < met.distanceToSqr(a))) met = hit.getLocation().subtract(off);
            }
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(1.5), t -> FlightMoves.foe(p, t))) {
                AABB box = t.getBoundingBox().inflate(.35, .1, .35);
                var on = box.clip(a, b);
                if (on.isPresent() && (met == null || on.get().distanceToSqr(a) < met.distanceToSqr(a))) met = on.get();
            }
            return met;
        }
        /** Down on them, at {@code at}. */
        final void land(Vec3 at, double fell) {
            double swift = Height.swift(p), radius = FlightGeometry.dropRadius(swift), blow = Height.blow(p);
            Vec3 floor = FlightMoves.ground(p, at.add(0, .5, 0), 5);
            // Off the top of somebody tall, it still goes into the floor they're standing on.
            if (floor.y < at.y - 4) floor = at;
            List<LivingEntity> hit = FlightMoves.foes(p, floor.add(0, .5, 0), radius);
            if (hit.size() == 1 && FlightHidden.peregrine(p)) blow *= 2;
            // Whoever they had by the collar gets there first.
            if (EntityCarryService.isCarrying(p) && SkyhookLift.cargo(p) instanceof LivingEntity cargo && FlightMoves.foe(p, cargo)) {
                EntityCarryService.hurl(p, Vec3.ZERO);
                FlightMoves.strike(p, cargo, blow, new Vec3(0, .4, 0));
            }
            for (LivingEntity t : hit) {
                if (!StyleHits.exposed(p, floor.add(0, .8, 0), Casts.centre(t))) continue;
                Vec3 out = FlightMoves.flat(t.position().subtract(floor), p.getYRot());
                FlightMoves.strike(p, t, blow, out.scale(.6 + .6 * swift).add(0, .45 + .25 * swift, 0));
            }
            if (!hit.isEmpty()) Height.spend(p);
            FlightMoves.show(p, Piece.FLIGHT_LANDING, floor.add(0, .06, 0), floor.add(0, 1.06, 0), radius * (hit.isEmpty() ? .8 : 1), null);
            chips(floor, radius);
            CameraShakePayload.sendAround(level, floor, radius * 4, (float) (.5 + .8 * swift), 12);
            FlightMoves.sound(p, floor, SoundEvents.WIND_CHARGE_BURST.value(), 1.4F, (float) (.8 - .25 * swift));
            FlightMoves.sound(p, floor, ModSounds.SKYBURST_BOOM.get(), (float) (.4 + .6 * swift), .65F);
            FlightService.setPlayerVelocity(p, Vec3.ZERO);
            FlightMoves.pose(p, ArmPose.FLIGHT_SPEND, 14);
            cushion(p, 40);
            FlightNodes.landed(p, floor, radius, blow, fell);
        }
        private void chips(Vec3 at, double radius) {
            var struck = level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - .3, at.z));
            if (!struck.isAir()) level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, struck), at.x, at.y + .1, at.z, (int) (radius * 8), radius * .35, .15, radius * .35, .25);
        }
        @Override protected void end() { super.end(); cushion(p, 40); }
    }

    /** Tap or hold. */
    static final class Drop extends Fall {
        final boolean hopped = p.onGround();
        Vec3 spot; boolean falling; int since;
        Drop(ServerPlayer p) {
            super(p);
            spot = FlightMoves.ground(p, p.position(), FlightGeometry.LINE);
            FlightMoves.pose(p, ArmPose.FLIGHT_COIL, AIM);
            FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_CHARGE, .8F, .7F);
        }
        @Override boolean falling() { return falling; }
        @Override boolean lands() { return !falling; }
        @Override protected boolean tick() {
            double radius = FlightGeometry.dropRadius(Height.swift(p));
            if (!falling) {
                boolean held = held(Move.DROP);
                if (hopped && age <= FlightGeometry.WIND_UP) go(new Vec3(0, .8, 0)); else FlightService.setPlayerVelocity(p, Vec3.ZERO);
                spot = held && age >= Press.HOLD ? looked() : FlightMoves.ground(p, p.position(), FlightGeometry.LINE);
                mark(spot, radius);
                if (age < FlightGeometry.WIND_UP + 1 || held && age < AIM) return true;
                falling = true;
                FlightMoves.pose(p, ArmPose.FLIGHT_FOLD, MOST);
                FlightMoves.mark(p, spot, radius);
                FlightMoves.sound(p, p.position(), ModSounds.FLIGHT_BOOST.get(), .8F, 1.2F);
                com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(p);
            }
            since++;
            mark(spot, radius);
            Vec3 way = spot.subtract(p.position()).normalize();
            if (way.y > -.2) way = new Vec3(way.x, -.2, way.z).normalize();
            Vec3 v = way.scale(Math.min(3.6, 1.2 + .24 * since) * (Height.HEIGHT.surging(p) ? 1.2 : 1));
            Vec3 met = meets(v);
            if (met != null || p.onGround() && since > 2) {
                Vec3 at = met == null ? p.position() : met;
                if (met != null) go(at.subtract(p.position()));
                land(at, top - at.y);
                return false;
            }
            return go(v) && since < MOST;
        }
        /** Where they look, lower than they are, or as far along as the ring can go. */
        private Vec3 looked() {
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            var hit = level.clip(new ClipContext(eye, eye.add(look.scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            Vec3 at = FlightMoves.ground(p, hit.getLocation(), FlightGeometry.LINE);
            return at.y < p.getY() - .5 ? at : spot;
        }
    }

    /** In a dive: down, and then flat along the ground through a whole line of them. */
    static final class Low extends Fall {
        final Vec3 way = FlightMoves.forward(p);
        final double blow = Height.blow(p);
        boolean running, paid; double gone; int since;
        Low(ServerPlayer p) { super(p); FlightMoves.pose(p, ArmPose.FLIGHT_FOLD, MOST); }
        @Override boolean falling() { return !running; }
        @Override boolean lands() { return true; }
        @Override protected boolean tick() {
            Vec3 at = p.position();
            if (!running) {
                Vec3 v = way.scale(.8).add(0, -1, 0).normalize().scale(Math.clamp(Height.speed(p) + .3, 1.8, 3.4));
                Vec3 ahead = FlightMoves.ground(p, at.add(way.scale(3)), FlightGeometry.LINE);
                mark(ahead.add(way.scale(FlightGeometry.RUN * .5)), 2);
                if (FlightMoves.above(p, 6) > 1.4 && age < MOST) { pay(FlightMoves.through(p, at, at.add(v), .5, blow, struck)); return go(v) || start(); }
                start();
            }
            double step = Math.max(.7, 1.7 - .06 * since++);
            Vec3 v = way.scale(step).add(0, FlightMoves.above(p, 3) > .5 ? -.35 : .06, 0);
            pay(FlightMoves.through(p, at, at.add(v), .9, blow, struck));
            if (since % 2 == 1) FlightMoves.show(p, Piece.FLIGHT_GUST, at.add(0, .1, 0), at.add(0, 1.1, 0), 1.6, null);
            gone += step;
            return go(v) && gone < FlightGeometry.RUN;
        }
        private boolean start() { running = true; FlightMoves.pose(p, ArmPose.FLIGHT_SKIM, 14); FlightMoves.sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1.1F, .9F); return true; }
        private void pay(List<LivingEntity> hit) { if (!hit.isEmpty() && !paid) { paid = true; Height.spend(p); } }
    }

    /** Flat out: up, over, and down on their heads. */
    static final class Over extends Fall {
        final Vec3 from = p.position(); final Vec3 to;
        Over(ServerPlayer p) {
            super(p);
            LivingEntity t = StyleHits.aimed(p, 22, 2);
            to = t != null ? t.position() : FlightMoves.ground(p, from.add(FlightMoves.forward(p).scale(12)), 20);
            Height.lift(p, 6);
            FlightMoves.pose(p, ArmPose.FLIGHT_FLIP, FlightGeometry.OVER);
            FlightMoves.sound(p, from, SoundEvents.BREEZE_JUMP, 1, 1.1F);
        }
        @Override boolean falling() { return age > FlightGeometry.OVER / 2; }
        @Override protected boolean tick() {
            mark(to, FlightGeometry.dropRadius(Height.swift(p)));
            Vec3 v = along(FlightGeometry.over(from, to, age / (double) FlightGeometry.OVER));
            if (v.length() > 3.6) v = v.normalize().scale(3.6);
            Vec3 met = falling() ? meets(v) : null;
            boolean clear = go(met == null ? v : met.subtract(p.position()));
            if (met == null && clear && age < FlightGeometry.OVER) return true;
            if (falling()) { Height.atLeast(p, 5); land(met == null ? p.position() : met, 5); }
            return false;
        }
    }

    /** Sneaking: out of it at the last moment, with the whole wind of it on them and the speed still theirs. */
    static final class Pull extends Fall {
        final Vec3 way = FlightMoves.forward(p);
        boolean out; int since; double speed;
        Pull(ServerPlayer p) { super(p); FlightMoves.pose(p, ArmPose.FLIGHT_FOLD, MOST); }
        @Override boolean falling() { return !out; }
        @Override boolean lands() { return true; }
        @Override protected boolean tick() {
            if (!out) {
                speed = Math.clamp(Height.speed(p) + .3, 1.6, 3.4);
                double above = FlightMoves.above(p, FlightGeometry.LINE);
                Vec3 v = way.scale(.45).add(0, -1, 0).normalize().scale(Math.min(speed, Math.max(.4, above - .6)));
                mark(FlightMoves.ground(p, p.position().add(way), FlightGeometry.LINE), FlightGeometry.PULL);
                if (above > 1.5 && age < MOST) { if (go(v)) return true; }
                out = true;
                wind();
            }
            since++;
            Vec3 at = p.position(), v = way.scale(Math.max(.9, speed * .75)).add(0, Math.min(.9, .12 * since), 0);
            FlightMoves.ram(p, at, at.add(v), struck);
            return go(v) && since < 12;
        }
        private void wind() {
            Vec3 floor = FlightMoves.ground(p, p.position(), 3);
            for (LivingEntity t : FlightMoves.foes(p, floor.add(0, .5, 0), FlightGeometry.PULL)) {
                struck.add(t.getUUID());
                Vec3 side = FlightMoves.flat(t.position().subtract(floor), p.getYRot());
                FlightMoves.strike(p, t, FlightMoves.damage(p, 2.5), side.scale(.5).add(0, .1, 0));
                Bursts.flatten(t, 40);
            }
            Height.lift(p, 8);
            FlightMoves.show(p, Piece.FLIGHT_GUST, floor.add(0, .1, 0), floor.add(0, 1.1, 0), FlightGeometry.PULL, null);
            FlightMoves.pose(p, ArmPose.FLIGHT_PULL, 14);
            FlightMoves.sound(p, floor, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.3F, .7F);
            CameraShakePayload.sendAround(level, floor, 14, .4F, 6);
            com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(p);
        }
    }

    /** Right after a dodge: on their head, and up again. */
    private static boolean stamp(ServerPlayer p, LivingEntity t) {
        Vec3 top = t.position().add(0, t.getBbHeight() + .05, 0);
        if (p.level().noCollision(p, p.getBoundingBox().move(top.subtract(p.position())))) StyleHits.blink(p, top);
        FlightMoves.strike(p, t, FlightMoves.damage(p, 2), new Vec3(0, -.2, 0));
        Bursts.flatten(t, 20);
        FlightMoves.hop(p, FlightGeometry.STAMP, 9);
        FlightMoves.pose(p, ArmPose.FLIGHT_HEEL, 10);
        FlightMoves.sound(p, top, SoundEvents.PLAYER_ATTACK_STRONG, 1, .9F);
        return true;
    }

    // ---- Landing soft
    public static void tick(ServerPlayer p) {
        Cushion c = CUSHIONED.get(p.getUUID());
        if (c != null && (c.level != p.serverLevel() || p.serverLevel().getGameTime() > c.until)) CUSHIONED.remove(p.getUUID());
    }
    public static boolean cancel(ServerPlayer p) {
        if (!(FlightMoves.body(p) instanceof Fall fall)) return false;
        fall.stop();
        FlightService.setPlayerVelocity(p, Vec3.ZERO);
        ArmPosePayload.clear(p);
        return true;
    }
    public static boolean consumeCushion(ServerPlayer p) {
        Cushion c = CUSHIONED.remove(p.getUUID());
        return c != null && c.level == p.serverLevel() && p.serverLevel().getGameTime() <= c.until;
    }
    public static void forget(ServerPlayer p) { cancel(p); CUSHIONED.remove(p.getUUID()); }
    static void cushion(ServerPlayer p, int ticks) { CUSHIONED.put(p.getUUID(), new Cushion(p.serverLevel(), p.serverLevel().getGameTime() + ticks)); }
    private record Cushion(ServerLevel level, long until) {}
}
