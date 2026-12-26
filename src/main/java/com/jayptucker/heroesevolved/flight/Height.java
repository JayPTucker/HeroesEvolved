package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * Height is speed that hasn't been spent yet. One number each, in blocks: how far they've fallen and still have to show for it. Falling
 * adds the drop, climbing takes it away, a hard turn takes a little, a blow takes half, and standing on the ground takes the lot.
 * Outside a fight it only draws the ribbons; in one it's how fast they fly and how hard they hit, and somebody who climbs on nothing
 * stalls. Forty blocks without touching anything lights <b>Terminal</b>: eight seconds in which nothing slows them down, and then they
 * black out until they come round or a friend touches them.
 */
public final class Height extends Reserve {
    public static final Height HEIGHT = new Height();
    /** Flags for the art. */
    public static final int FIGHTING = 0, STALLED = 1, FOLDED = 2, HANGING = 3, OUT = 4, WARM = 5, LOADED = 6;

    static final class Body {
        final Pool pool;
        Vec3 last;
        /** Without touching anything: how far down, and how many ticks level since. */
        double drop, climbed, speed, fall, given;
        int level, grounded, stall;
        long fought = -1000, warm = -1000, counted = -1000;
        Vec3 heading = Vec3.ZERO, step = Vec3.ZERO;
        Body(Pool pool) { this.pool = pool; last = pool.player.position(); }
    }
    private final Map<UUID, Body> bodies = new HashMap<>();

    private Height() { super(ModAbilities.FLIGHT_ID); }

    /** Nobody starts with any: they're standing on the ground. */
    @Override public Pool pool(ServerPlayer p) { return body(p).pool; }
    Body body(ServerPlayer p) {
        Pool pool = super.pool(p);
        Body b = bodies.get(p.getUUID());
        if (b == null || b.pool != pool) { pool.amount = 0; bodies.put(p.getUUID(), b = new Body(pool)); }
        return b;
    }
    @Override public double capacity(ServerPlayer p) { return FlightGeometry.room(FlightMoves.level(p)); }

    // ---- What moves ask
    public static double fallen(ServerPlayer p) { return HEIGHT.authorized(p) ? HEIGHT.pool(p).amount : 0; }
    /** 0 to 1: how much of their best speed they've got. */
    public static double swift(ServerPlayer p) { return Math.min(1, fallen(p) / (FlightMoves.has(p, FlightNodes.RAM_AIR) ? FlightGeometry.RAM_AIR : FlightGeometry.FULL)); }
    /** What the next blow lands for. */
    public static double blow(ServerPlayer p) {
        Body b = HEIGHT.body(p);
        return FlightGeometry.blow(Math.max(b.pool.amount, now(p) <= b.counted ? 12 : 0), FlightMoves.level(p));
    }
    /** A blow has landed: it cost them half. */
    static void spend(ServerPlayer p) {
        Body b = HEIGHT.body(p);
        b.counted = -1000;
        fought(p);
        if (!b.pool.surging) b.pool.amount *= FlightMoves.has(p, FlightNodes.HEDGEHOP) && FlightMoves.above(p, 3) < 3 ? .75 : .5;
        HEIGHT.sync(p, true);
    }
    /** All of it has gone into somebody else. */
    static void handOver(ServerPlayer p) { Body b = HEIGHT.body(p); if (!b.pool.surging) b.pool.amount = 0; b.counted = -1000; HEIGHT.sync(p, true); }
    static void give(ServerPlayer p, double blocks) { Pool pool = HEIGHT.pool(p); pool.amount = Math.clamp(pool.amount + blocks, 0, HEIGHT.capacity(p)); HEIGHT.sync(p, true); }
    static void atLeast(ServerPlayer p, double blocks) { double short_ = blocks - fallen(p); if (short_ > 0) give(p, short_); }
    /** The next {@code blocks} up are on the house. */
    static void lift(ServerPlayer p, double blocks) { HEIGHT.body(p).given = blocks; }
    /** Six O'Clock: the next blow counts as a fall from twelve blocks. */
    static void count(ServerPlayer p, int ticks) { HEIGHT.body(p).counted = now(p) + ticks; HEIGHT.sync(p, true); }

    public static boolean fighting(ServerPlayer p) { return now(p) - HEIGHT.body(p).fought < FlightGeometry.FIGHT; }
    static void fought(ServerPlayer p) { HEIGHT.body(p).fought = now(p); }
    /** What the wheel's speed is multiplied by: nothing outside a fight, and how far they've fallen inside one. */
    public static double pace(ServerPlayer p) {
        if (HEIGHT.surging(p)) return 1.25;
        return fighting(p) ? .7 + .5 * swift(p) : 1;
    }
    public static boolean stalled(ServerPlayer p) { return HEIGHT.body(p).stall > 0; }
    /** Nothing answers: a stall, or out cold after Terminal. */
    public static boolean limp(ServerPlayer p) { return HEIGHT.authorized(p) && (stalled(p) || HEIGHT.spent(p)); }
    /** Really going, blocks a tick, over the last few ticks, and really going down. */
    public static double speed(ServerPlayer p) { return HEIGHT.body(p).speed; }
    public static Vec3 heading(ServerPlayer p) {
        Vec3 way = HEIGHT.body(p).step;
        return way.lengthSqr() < 1e-4 ? p.getLookAngle() : way.normalize();
    }
    public static boolean diving(ServerPlayer p) {
        Body b = HEIGHT.body(p);
        return b.fall > .3 && b.fall > b.speed * .55;
    }
    static void warmed(ServerPlayer p) { HEIGHT.body(p).warm = now(p); }

    // ---- What it does each tick
    @Override protected double income(ServerPlayer p, Pool pool) {
        Body b = body(p);
        Vec3 at = p.position(), step = at.subtract(b.last);
        b.last = at;
        if (step.lengthSqr() > 30 * 30) { b.step = Vec3.ZERO; return 0; }
        b.step = b.step.lerp(step, .4);
        b.speed = b.step.length();
        b.fall = -b.step.y;
        if (b.stall > 0 && --b.stall == 0) b.climbed = 0;
        if (p.isInWaterOrBubble() || p.isPassenger()) { b.drop = 0; return -pool.amount; }
        if (p.onGround() && !FlightMoves.lands(p)) {
            b.drop = b.climbed = 0;
            glow(pool, 0);
            // A few ticks' grace: a kick off the ground straight after a landing keeps what was left.
            return ++b.grounded > 8 ? -Math.max(.5, pool.amount * .25) : 0;
        }
        b.grounded = 0;
        double change = 0;
        if (step.y < -.02) { change = -step.y; b.drop -= step.y; b.climbed = Math.max(0, b.climbed + step.y * 3); b.level = 0; }
        else {
            if (step.y > .05 || ++b.level > 10) b.drop = 0;
            boolean free = now(p) - b.warm < 5 || FlightMoves.drives(p);
            double paid = Math.max(0, step.y - b.given);
            b.given = Math.max(0, b.given - Math.max(0, step.y));
            if (step.y > .02 && now(p) - b.warm >= 5) change = -paid;
            if (step.y > .02 && !free && fighting(p) && pool.amount < .5 && FlightService.hasActiveSession(p)) {
                b.climbed += step.y;
                if (b.climbed > FlightGeometry.STALLS && safeToStall(p)) stall(p, b);
            }
        }
        // A turn of more than sixty degrees a second costs a little, down to nothing under three blocks with Hedgehop.
        Vec3 flat = step.multiply(1, 0, 1);
        if (flat.length() > .4) {
            Vec3 way = flat.normalize();
            if (b.heading.lengthSqr() > 0 && b.heading.dot(way) < Math.cos(Math.toRadians(3)) && !(FlightMoves.has(p, FlightNodes.HEDGEHOP) && FlightMoves.above(p, 3) < 3)) change -= .1;
            b.heading = way;
        }
        glow(pool, b.drop / FlightGeometry.TERMINAL);
        return change;
    }
    private void glow(Pool pool, double k) { if (!pool.given && !pool.surging && !spent(pool.player)) pool.glow = Math.clamp(k, 0, 1); }
    private void stall(ServerPlayer p, Body b) {
        b.stall = FlightGeometry.STALL; b.climbed = 0;
        FlightMoves.say(p, "flight.heroesevolved.stall");
        FlightMoves.sound(p, p.position(), SoundEvents.PHANTOM_FLAP, 1, .6F);
        FlightMoves.pose(p, ArmPose.FLIGHT_STALL, FlightGeometry.STALL);
        FlightMoves.show(p, Piece.FLIGHT_GUST, p.position().add(0, .9, 0), p.position().add(0, 1.9, 0), .8, p);
    }
    /** Never over lava, and never over nothing. */
    private static boolean safeToStall(ServerPlayer p) {
        double above = FlightMoves.above(p, 24);
        if (above >= 24) return p.getY() > p.level().getMinBuildHeight() + 30;
        return !p.level().getFluidState(BlockPos.containing(p.getX(), p.getY() - above - .5, p.getZ())).is(net.minecraft.tags.FluidTags.LAVA);
    }

    // ---- Terminal
    @Override protected int safeTicks(ServerPlayer p) { return FlightGeometry.TERMINAL_TICKS; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return FlightGeometry.BLACK_OUT + Math.max(0, held - FlightGeometry.TERMINAL_TICKS); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        pool.amount = capacity(p);
        if (!FlightService.hasActiveSession(p)) FlightService.startFlightSession(p, 0);
        Vec3 at = p.position().add(0, .9, 0);
        FlightMoves.show(p, Piece.FLIGHT_BOOM, at, at.add(heading(p)), 3, p);
        FlightMoves.sound(p, p.position(), com.jayptucker.heroesevolved.sounds.ModSounds.SKYBURST_BOOM.get(), 1.3F, .7F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(p.serverLevel(), p.position(), 24, .5F, 8);
        FlightMoves.say(p, "flight.heroesevolved.terminal");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        Body b = body(p);
        Vec3 step = p.position().subtract(b.last);
        b.last = p.position();
        if (step.lengthSqr() < 900) { b.step = b.step.lerp(step, .4); b.speed = b.step.length(); b.fall = -b.step.y; }
        pool.amount = capacity(p);
        if (over == 1) FlightMoves.say(p, "flight.heroesevolved.terminal_over");
        if (over >= FlightGeometry.TERMINAL_MOST - FlightGeometry.TERMINAL_TICKS || p.isInWaterOrBubble()) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        pool.amount = 0;
        if (!p.isAlive()) return;
        int out = spentTicks(p, held);
        FlightMoves.quit(p);
        FlightMoves.pose(p, ArmPose.FLIGHT_OUT, out);
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, out, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, out, 5, false, false));
        StyleMotion.cushion(p, out + 100);
        FlightMoves.sound(p, p.position(), SoundEvents.PHANTOM_FLAP, 1.2F, .4F);
        FlightMoves.say(p, "flight.heroesevolved.black_out");
    }
    /** A friend has caught them, or only touched them. */
    static void wake(ServerPlayer p) {
        Pool pool = HEIGHT.pool(p);
        if (!HEIGHT.spent(p)) return;
        pool.spentUntil = -1000;
        p.removeEffect(MobEffects.BLINDNESS); p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        FlightMoves.say(p, "flight.heroesevolved.come_round");
        FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_WHIRL, .8F, 1.5F);
        HEIGHT.sync(p, true);
    }

    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        for (Pool pool : pools()) {
            ServerPlayer p = pool.player;
            if (!p.isAlive() || !limp(p) || p.isSpectator()) continue;
            p.resetFallDistance();
            if (spent(p) && now(p) % 4 == 0 && !p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(1.2),
                    t -> t != p && t.isAlive() && Allies.allied(p, t)).isEmpty()) { wake(p); continue; }
            // Wings or not, down they come.
            if (!p.onGround() && !p.isInWaterOrBubble()) {
                Vec3 v = p.getDeltaMovement();
                FlightService.setPlayerVelocity(p, new Vec3(v.x * .92, Math.max(-1.6, Math.min(0, v.y) - .08), v.z * .92));
            }
        }
    }
    @Override protected int flags(ServerPlayer p) {
        return (fighting(p) ? 1 << FIGHTING : 0) | (stalled(p) ? 1 << STALLED : 0) | (FlightMoves.folded(p) ? 1 << FOLDED : 0) | (Wings.hanging(p) ? 1 << HANGING : 0)
                | (spent(p) ? 1 << OUT : 0) | (now(p) - body(p).warm < 5 ? 1 << WARM : 0) | (now(p) <= body(p).counted ? 1 << LOADED : 0);
    }
    @Override public void forget(ServerPlayer p) { super.forget(p); bodies.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); bodies.clear(); }
}
