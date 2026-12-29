package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.aurora.Iron;
import com.jayptucker.heroesevolved.aurora.Lodes;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSpeedControl;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.FlightVisualStatePayload;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.SkyburstMotionPayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Getting around on a new-world power, the same double tap of Jump for both: Aurora's <b>Field Surf</b> (a board of
 * Lodes riding the planet's field just over the ground from Level 6, and off it from 20) and Sunborn's <b>Sunflight</b>
 * (from Level 10, handled like Flight: the wheel's speeds, the body along its path, a hover when Forward is let go).
 * The server flies the body from what the keys ask for, eased the way Flame Flight is ({@code pyro/PyroFlightService}).
 */
public final class Soaring {
    private static final ResourceLocation PERMISSION = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "soaring");
    public static final int SURF_LEVEL = 6, SURF_FLY_LEVEL = 20, SUNFLIGHT_LEVEL = 10;
    /** How many Lodes the board is made of, how high it rides, and its speed in blocks a tick (a sprint is .28). */
    public static final int BOARD_LODES = 4;
    public static final double RIDE_HEIGHT = .5, SURF_SPEED = .46, SURF_FLY_SPEED = .62;
    /** How far the ground may drop away before the board falls to it instead of gliding down. */
    private static final double REACH_DOWN = 3.2;
    private static final int TAKEOFF = 8;
    private static final double TOP_SPEED = 5.8;

    public enum Kind { SURF, SUN,
        /** Overgrowth's Runner ({@code overgrowth/Runner}): a stem that carries them, never flight. */
        RUNNER }

    public static final class Ride {
        public final ServerPlayer p;
        public final Kind kind;
        final ServerLevel level;
        final boolean priorFlying;
        float forward, strafe;
        boolean rise, descend, wasRising;
        long lastInput;
        public int age, step = 2, takeoff, hop, boost;
        /** Aurora's board has left the ground (Level 20), or Sunborn is in the air at all. */
        public boolean flying, airborne;
        double fall;
        Vec3 cruising;
        int over;

        Ride(ServerPlayer p, Kind kind) {
            this.p = p; this.kind = kind; level = p.serverLevel(); priorFlying = p.getAbilities().flying; lastInput = level.getGameTime();
            takeoff = p.onGround() && kind == Kind.SUN ? TAKEOFF : 0;
            flying = kind == Kind.SUN;
        }
        public boolean moving() { return Math.abs(forward) + Math.abs(strafe) > .01; }
        public float forward() { return forward; }
        public float strafe() { return strafe; }
        public boolean descend() { return descend; }
    }

    private static final Map<UUID, Ride> RIDES = new HashMap<>();

    private Soaring() {}

    public static Ride ride(ServerPlayer p) { Ride r = RIDES.get(p.getUUID()); return r != null && r.p == p ? r : null; }

    public static boolean riding(ServerPlayer p, Kind kind) { Ride r = ride(p); return r != null && r.kind == kind; }

    /** Their down key: a rider's client keeps Sneak to itself, so this is how a press knows it is held. */
    public static boolean descending(ServerPlayer p) { Ride r = ride(p); return r != null && r.descend; }

    /** Which way of flying a double tap of Jump would start for {@code p}, or null. */
    public static Kind kind(ServerPlayer p) {
        if (NewPowers.wields(p, NewPowers.AURORA) && NewPowers.level(p, NewPowers.AURORA) >= SURF_LEVEL) return Kind.SURF;
        if (NewPowers.wields(p, NewPowers.SUNBORN) && NewPowers.level(p, NewPowers.SUNBORN) >= SUNFLIGHT_LEVEL) return Kind.SUN;
        if (NewPowers.wields(p, NewPowers.OVERGROWTH) && NewPowers.level(p, NewPowers.OVERGROWTH) >= com.jayptucker.heroesevolved.overgrowth.Runner.LEVEL) return Kind.RUNNER;
        return null;
    }

    private static boolean allowed(ServerPlayer p, Kind kind) {
        return kind(p) == kind && PowerRules.canAct(p) && p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isFallFlying()
                && (kind != Kind.SUN || !p.isInWaterOrBubble());
    }

    public static boolean toggle(ServerPlayer p) {
        if (ride(p) != null) { stop(p, true); return true; }
        // A Mirage has no way of flying: they were somewhere else all along.
        if (NewPowers.wields(p, NewPowers.MIRAGE)) return com.jayptucker.heroesevolved.mirage.HereAllAlong.go(p);
        Kind kind = kind(p);
        // No wings: a Duplication's others throw them up, and an electrokinetic's double tap throws a line to slide along.
        if (kind == null) return NewPowers.wields(p, NewPowers.DUPLICATION) ? com.jayptucker.heroesevolved.duplication.GettingAround.legUp(p) : com.jayptucker.heroesevolved.electro.HighWire.toggle(p);
        if (!allowed(p, kind)) return false;
        if (kind == Kind.SURF && Lodes.LODES.of(p) < BOARD_LODES) { say(p, "aurora.heroesevolved.no_board"); return false; }
        if (kind == Kind.SUN && Daylight.DAYLIGHT.of(p) < 3) { say(p, "sunborn.heroesevolved.too_dim"); return false; }
        if (kind == Kind.RUNNER && !com.jayptucker.heroesevolved.overgrowth.Runner.started(p)) return false;
        var attribute = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute == null) return false;
        Ride r = new Ride(p, kind);
        RIDES.put(p.getUUID(), r);
        attribute.addOrUpdateTransientModifier(new AttributeModifier(PERMISSION, 1, AttributeModifier.Operation.ADD_VALUE));
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.resetFallDistance();
        if (kind == Kind.SURF) {
            // The Lodes slide down under the feet: they are out of the orbit for as long as the board is.
            Reserve.Pool pool = Lodes.LODES.pool(p);
            pool.amount -= BOARD_LODES; pool.away = BOARD_LODES;
            Lodes.LODES.sync(p, true);
            SetPiecePayload.send(r.level, Piece.AURORA_BOARD, p.position(), p.position().add(p.getLookAngle()), 1, p);
            r.level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, .5F, 1.6F);
            push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, .3, 0));
        } else if (kind == Kind.RUNNER) {
            com.jayptucker.heroesevolved.overgrowth.Bark.BARK.sync(p, true);
            push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, .34, 0));
        } else {
            SetPiecePayload.send(r.level, Piece.SUN_TAKEOFF, p.position(), p.position().add(0, 1, 0), p.onGround() ? 1.4F : 1, p);
            r.level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, .7F, 1.7F);
            push(p, new Vec3(0, .5, 0));
            FlightVisualSyncService.syncToTrackingPlayers(p);
        }
        return true;
    }

    public static void stop(ServerPlayer p, boolean soft) {
        Ride r = RIDES.remove(p.getUUID());
        if (r == null) return;
        var attribute = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute != null) attribute.removeModifier(PERMISSION);
        p.getAbilities().flying = r.priorFlying && p.mayFly();
        p.onUpdateAbilities();
        p.resetFallDistance();
        if (r.kind == Kind.SURF) {
            Reserve.Pool pool = Lodes.LODES.pool(p);
            pool.amount = Math.min(Lodes.LODES.capacity(p), pool.amount + pool.away); pool.away = 0;
            Lodes.LODES.sync(p, true);
        }
        if (r.kind == Kind.RUNNER) com.jayptucker.heroesevolved.overgrowth.Runner.stopped(p);
        if (!p.isAlive()) return;
        StyleMotion.cushion(p, 80);
        if (soft && (r.flying || r.kind == Kind.RUNNER)) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
            push(p, p.getDeltaMovement().multiply(.4, .25, .4));
        }
        if (r.kind == Kind.SUN) FlightVisualSyncService.syncToTrackingPlayers(p);
        else if (r.kind == Kind.RUNNER) com.jayptucker.heroesevolved.overgrowth.Bark.BARK.sync(p, true);
        else Lodes.LODES.sync(p, true);
    }

    public static void input(ServerPlayer p, float forward, float strafe, boolean rise, boolean descend) {
        Ride r = ride(p);
        if (r == null || !Float.isFinite(forward) || !Float.isFinite(strafe)) return;
        r.forward = Math.clamp(forward, -1, 1); r.strafe = Math.clamp(strafe, -1, 1); r.rise = rise; r.descend = descend;
        r.lastInput = r.level.getGameTime();
    }

    private static int steps(ServerPlayer p) { return FlightSpeedControl.maximumStep(MimicryService.workingTier(p, NewPowers.SUNBORN)); }

    public static void changeSpeed(ServerPlayer p, int direction) {
        Ride r = ride(p);
        if (r == null || r.kind != Kind.SUN || direction == 0 || p.onGround() || !PowerRules.canAct(p)) return;
        int step = FlightSpeedControl.adjust(r.step, direction, MimicryService.workingTier(p, NewPowers.SUNBORN));
        if (step == r.step) return;
        r.step = step;
        if (step == 0) push(p, p.getDeltaMovement().scale(.25));
        FlightVisualSyncService.syncToTrackingPlayers(p);
        p.displayClientMessage(Component.translatable("message.heroesevolved.flight_speed", step + 1, steps(p) + 1), true);
    }

    /** A burst on top of it (Solar Wind, Sun Walk): three times as fast for {@code ticks}. */
    public static boolean boost(ServerPlayer p, int ticks) {
        Ride r = ride(p);
        if (r == null) return false;
        r.boost = ticks;
        return true;
    }
    public static boolean boosted(ServerPlayer p) { Ride r = ride(p); return r != null && r.boost > 0; }

    /** A heavy blow bucks the board. */
    public static void buck(ServerPlayer p) {
        if (!riding(p, Kind.SURF)) return;
        stop(p, false);
        SetPiecePayload.send(p.serverLevel(), Piece.AURORA_HOME, p.position(), p.position().add(0, 1, 0), BOARD_LODES, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1, .8F);
    }

    public static void tick(MinecraftServer server) {
        for (Ride r : List.copyOf(RIDES.values())) {
            ServerPlayer p = r.p;
            if (r.level != p.serverLevel() || p.isRemoved() || !allowed(p, r.kind)) { stop(p, p.isAlive()); continue; }
            r.age++;
            p.resetFallDistance();
            if (!p.getAbilities().flying) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
            if (r.level.getGameTime() - r.lastInput > 10) { r.forward = r.strafe = 0; r.rise = r.descend = false; }
            if (r.boost > 0) r.boost--;
            if (!(r.kind == Kind.SURF ? surf(r) : r.kind == Kind.RUNNER ? com.jayptucker.heroesevolved.overgrowth.Runner.ride(r) : sun(r))) continue;
            r.wasRising = r.rise;
        }
    }

    // ---- Field Surf

    private static boolean surf(Ride r) {
        ServerPlayer p = r.p;
        boolean iron = r.age % 5 == 0 ? (r.over = Iron.under(p) ? 6 : Math.max(0, r.over - 1)) > 0 : r.over > 0;
        double place = r.level.dimension() == Level.NETHER || r.level.dimension() == Level.END ? .75 : iron ? 1.35 : 1;
        // A held drain, half over iron, more in the air.
        if (r.age % 10 == 0 && !OverexertionService.drain(p, (r.flying ? 1.6 : 1) * (iron ? .5 : 1) * (r.moving() ? 1 : .6))) { stop(p, true); return false; }
        boolean canFly = NewPowers.level(p, NewPowers.AURORA) >= SURF_FLY_LEVEL;
        Vec3 ahead = flat(p.getLookAngle(), p.getYRot()), right = new Vec3(-ahead.z, 0, ahead.x);
        if (StyleMotion.dashing(p)) { r.cruising = null; return true; }
        double ground = ground(r, p.position()), next = r.moving() ? ground(r, p.position().add(p.getDeltaMovement().multiply(1, 0, 1).scale(2.2))) : ground;
        double over = Double.isNaN(ground) ? Double.MAX_VALUE : p.getY() - ground;
        if (r.flying && !r.rise && over < RIDE_HEIGHT + .35) r.flying = false;
        if (!r.flying && r.rise && !r.wasRising && r.hop == 0 && over < 1.2) { r.hop = 7; r.level.playSound(null, p.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, .5F, 1.5F); }
        if (!r.flying && canFly && r.rise && r.wasRising && r.hop == 0) { r.flying = true; Lodes.LODES.sync(p, true); }
        // On the ground Sneak steps off; in the air it sinks.
        if (!r.flying && r.descend && r.hop == 0 && over < 1.4) { stop(p, false); return false; }
        Vec3 wish = ahead.scale(r.forward).add(right.scale(-r.strafe));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        double speed = (r.flying ? SURF_FLY_SPEED : SURF_SPEED) * place * (r.boost > 0 ? 3 : 1);
        if (r.boost > 0 && wish.lengthSqr() < .1) wish = ahead;
        Vec3 desired;
        if (r.flying) {
            Vec3 look = p.getLookAngle();
            // Climbing is the view's business once it flies, with Jump and Sneak straight up and down.
            double vy = r.forward > 0 ? look.y * speed : 0;
            desired = wish.scale(speed * (r.forward > 0 ? Math.max(.35, look.horizontalDistance()) : 1)).add(0, vy + (r.rise ? .38 : 0) - (r.descend ? .38 : 0), 0);
            r.fall = 0;
        } else {
            double vy;
            double best = Double.isNaN(ground) ? next : Double.isNaN(next) ? ground : Math.max(ground, next);
            if (r.hop > 0) { r.hop--; vy = .42 * r.hop / 7.0 + .06; r.fall = 0; }
            else if (Double.isNaN(best)) { r.fall = Math.min(1.6, (r.fall + .08) * .98); vy = -r.fall; }
            else { vy = Math.clamp((best + RIDE_HEIGHT - p.getY()) * .45, -.55, .5); r.fall = 0; }
            desired = wish.scale(speed).add(0, vy, 0);
        }
        Vec3 velocity = FlightService.withoutFriction(p, p.getDeltaMovement(), r.cruising);
        Vec3 eased = velocity.lerp(desired, r.moving() || r.boost > 0 ? .24 : .3);
        if (!r.flying) eased = new Vec3(eased.x, desired.y, eased.z);
        fly(r, eased);
        return true;
    }

    /** The top of what the board can ride at {@code at} (the field runs over water and lava too), or NaN with nothing near. */
    private static double ground(Ride r, Vec3 at) {
        if (!r.level.hasChunkAt(BlockPos.containing(at))) return r.p.getY() - RIDE_HEIGHT;
        BlockHitResult hit = r.level.clip(new ClipContext(at.add(0, 1.25, 0), at.add(0, -REACH_DOWN, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, r.p));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? Double.NaN : hit.getLocation().y;
    }

    private static Vec3 flat(Vec3 look, float yaw) {
        Vec3 flat = look.multiply(1, 0, 1);
        return flat.lengthSqr() > 1e-4 ? flat.normalize() : Vec3.directionFromRotation(0, yaw);
    }

    // ---- Sunflight

    private static boolean sun(Ride r) {
        ServerPlayer p = r.p;
        boolean cruising = r.forward > 0 && r.step > 0 || r.boost > 0;
        // Paid in Daylight each tick: Daylight.income gives back at least as much under an open sun, so flying there is free.
        double cost = Daylight.FLIGHT_HOVER + (cruising ? Daylight.FLIGHT_STEP * Math.max(1, r.step) : 0);
        if (!Daylight.DAYLIGHT.surging(p) && Daylight.DAYLIGHT.of(p) < cost) {
            // Run dry, the glow gutters out into a slow glide down, never a drop.
            say(p, "sunborn.heroesevolved.gutters");
            stop(p, true);
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false));
            return false;
        }
        Daylight.DAYLIGHT.spend(p, cost);
        if (!p.onGround()) r.airborne = true;
        else if (r.airborne && r.takeoff == 0) { stop(p, false); return false; }
        r.step = Math.min(r.step, steps(p));
        if (r.takeoff > 0) {
            r.takeoff--;
            r.cruising = null;
            push(p, new Vec3(0, .55, 0));
            return true;
        }
        if (StyleMotion.dashing(p)) { r.cruising = null; return true; }
        Vec3 look = p.getLookAngle(), right = Vec3.directionFromRotation(0, p.getYRot() - 90);
        Vec3 wish = r.boost > 0 ? look : look.scale(r.forward).add(right.scale(r.strafe));
        if (wish.lengthSqr() > 1) wish = wish.normalize();
        double cruise = r.step == 0 ? .22 : FlightService.heldToLoadedWorld(p,
                FlightSpeedControl.speed(r.step, HeroesEvolvedConfig.COMMON.flightCruiseSpeed.get()), wish.lengthSqr() > .01 ? wish.normalize() : look);
        if (r.boost > 0) cruise = FlightService.heldToLoadedWorld(p, Math.min(TOP_SPEED, Math.max(1.2, cruise) * 3), look);
        double vertical = (r.rise ? .5 : 0) - (r.descend ? .5 : 0);
        Vec3 desired = wish.scale(cruise).add(0, vertical, 0);
        boolean moving = r.moving() || r.boost > 0 || vertical != 0;
        // Hovering, the body breathes with the glow.
        if (!moving) desired = new Vec3(0, Math.sin(r.age * .09) * .018, 0);
        if (desired.length() > TOP_SPEED) desired = desired.normalize().scale(TOP_SPEED);
        Vec3 velocity = FlightService.withoutFriction(p, p.getDeltaMovement(), r.cruising);
        double along = desired.lengthSqr() < .01 || velocity.lengthSqr() < .01 ? 1 : desired.normalize().dot(velocity.normalize());
        // Letting go of Forward brakes to a hover, harder than turning does.
        fly(r, velocity.lerp(desired, moving ? .2 + .16 * (1 - Math.max(0, along)) + (r.boost > 0 ? .2 : 0) : .3));
        if (r.age % 5 == 0) FlightVisualSyncService.syncToTrackingPlayers(p);
        return true;
    }

    /** Moves a rider whose going is worked out elsewhere (the Runner), swept like any other. */
    public static void go(Ride r, Vec3 next) { fly(r, next); }
    private static void fly(Ride r, Vec3 next) {
        Vec3 pushed = next.lengthSqr() >= 1 ? SpeedService.swept(r.p, next, point -> com.jayptucker.heroesevolved.entity.EntityCarryService.canTravelTo(r.p, point), false)
                .subtract(r.p.position()) : next;
        push(r.p, pushed);
        r.cruising = pushed;
    }

    /** What every client is told of a Sunborn in flight: Flight's own body pose, marked as light rather than wind or fire. */
    public static FlightVisualStatePayload visual(ServerPlayer p) {
        Ride r = ride(p);
        if (r == null || r.kind != Kind.SUN) return null;
        boolean along = !p.onGround() && r.takeoff == 0 && (r.forward > 0 && r.step > 0 || r.boost > 0) && p.getDeltaMovement().lengthSqr() > .04;
        return new FlightVisualStatePayload(p.getId(), along, false, true, r.step, FlightVisualStatePayload.SUNFLIGHT
                | (r.takeoff > 0 ? FlightVisualStatePayload.TAKEOFF : 0));
    }

    private static void push(ServerPlayer p, Vec3 velocity) {
        p.setDeltaMovement(velocity);
        if (p.connection == null) return;
        if (velocity.lengthSqr() > 3.8 * 3.8) PacketDistributor.sendToPlayer(p, new SkyburstMotionPayload(velocity));
        else p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }

    private static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }

    public static void clear() { RIDES.clear(); }
}
