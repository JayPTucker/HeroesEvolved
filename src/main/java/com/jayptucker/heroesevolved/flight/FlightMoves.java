package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The one door in for the five core moves. Each reads how its key was pressed and starts the matching move in {@link Wings} (Free
 * Flight), {@link Bursts} (Skyburst), {@link DiveBombService} (Meteor Drop), {@link SkyhookLift} or {@link Tempests}. They choose where
 * the body goes; {@link Height} says how fast, and what whoever is in the way gets hit with. A flyer is nearly always in the air, so
 * the press other powers read as "in the air" is "in a dive" here. Skyburst and Meteor Drop together, forty blocks into a fall, are
 * Terminal.
 */
public final class FlightMoves {
    public enum Move {
        FLY("flight_toggle"), BURST("flight_launch"), DROP("flight_dive_bomb"), HOOK("flight_skyward_grab"), TEMPEST("flight_cyclone");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private FlightMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or an empath is flying on it. */
    static boolean mine(ServerPlayer p) { return !p.isSpectator() && (NewPowers.wields(p, ModAbilities.FLIGHT_ID) || FlightService.isFlightAuthorized(p)); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.FLIGHT_ID); }

    // ---- How a key was pressed
    /** Flat out: sprinting on the ground, or cruising as fast as a run or better. */
    static boolean flatOut(ServerPlayer p) {
        if (p.onGround()) return p.isSprinting();
        return Height.speed(p) > .85 && Height.heading(p).horizontalDistance() > .7;
    }
    public static Press how(ServerPlayer p) {
        if (Press.dodged(p)) return Press.DODGE;
        if (p.isShiftKeyDown()) return Press.SNEAK;
        if (!p.onGround() && Height.diving(p)) return Press.AIR;
        return flatOut(p) ? Press.SPRINT : Press.TAP;
    }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || p.isPassenger() || p.isFallFlying() || !PowerRules.canAct(p)) return false;
        if (Height.HEIGHT.spent(p)) return refuse(p, "flight.heroesevolved.out_cold");
        if (Height.stalled(p)) return refuse(p, "flight.heroesevolved.stall");
        if (p.isInWaterOrBubble()) return false;
        if (move == Move.FLY) return true;
        if (!free(p)) return false;
        Press how = how(p);
        return switch (move) {
            case BURST -> how != Press.DODGE || attacker(p, 8) != null || refuse(p, "flight.heroesevolved.nobody");
            case DROP -> how != Press.SNEAK || !p.onGround() || refuse(p, "flight.heroesevolved.not_up");
            case HOOK -> SkyhookLift.canUse(p, how);
            default -> true;
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }
    /** Whether nothing else has hold of the body. */
    public static boolean free(ServerPlayer p) {
        return PowerRules.canAct(p) && !drives(p) && !FlightDynamicsService.isCharging(p) && !FlightService.isCycloneActive(p) && !FlightSkillService.isRolling(p) && !Cutback.passing(p);
    }

    /** Free, before any cost: marks the key as down, starts and ends Terminal, and answers a press while its move is running. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        Height h = Height.HEIGHT;
        if (move == Move.BURST && Press.held(p, Move.DROP.key) || move == Move.DROP && Press.held(p, Move.BURST.key)) {
            if (h.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - h.pool(p).surgeAt >= 12) h.endSurge(p);
                return true;
            }
            if (h.ready(p) && mine(p) && !p.onGround()) { quit(p); return h.surge(p, false); }
        }
        if (move != Move.FLY && Casts.stop(p, Wings.Hang.class)) return false;
        return switch (move) {
            case FLY -> Casts.stop(p, Wings.Hang.class) || Casts.stop(p, Wings.Fold.class);
            case BURST -> c.modifierHeld() && FlightDynamicsService.cancelSkyburst(p) || Bursts.again(p);
            case DROP -> DiveBombService.again(p);
            case HOOK -> SkyhookLift.dropIce(p) || SkyhookLift.again(p);
            case TEMPEST -> Tempests.again(p);
        };
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, how(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case FLY -> Wings.press(p, how);
            case BURST -> Bursts.press(p, how);
            case DROP -> DiveBombService.press(p, how);
            case HOOK -> SkyhookLift.press(p, how);
            case TEMPEST -> Tempests.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.FLIGHT_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) {
        Press.up(p, move.key);
        if (move == Move.BURST) FlightDynamicsService.releaseSkyburst(p);
        if (move == Move.TEMPEST && FlightService.isCycloneActive(p)) FlightService.letGoTempest(p);
    }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever happens to them: a gust on its way, a twister left turning. */
    abstract static class Wind extends Casts.Cast {
        Wind(ServerPlayer p) { super(p, ModAbilities.FLIGHT_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has the whole body, and says where it goes. */
    abstract static class Body extends Wind {
        /** Whoever this one has been through already. */
        final Set<UUID> struck = new java.util.HashSet<>();
        Body(ServerPlayer p) {
            super(p);
            if (!FlightService.hasActiveSession(p)) FlightService.startFlightSession(p, 0);
            FlightDynamicsService.stopBurst(p);
            // One at a time: whatever had them hands them over.
            Body was = body(p);
            if (was != null) was.stop();
            com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(p);
        }
        @Override protected boolean loose() { return false; }
        /** Whether it is moving them right now: cruise and the stall leave it alone. */
        boolean drives() { return true; }
        /** Whether touching the ground is part of it. */
        boolean lands() { return false; }
        /** Arms in, chin down. */
        boolean folded() { return false; }
        @Override protected void end() {
            p.resetFallDistance();
            com.jayptucker.heroesevolved.network.FlightVisualSyncService.syncToTrackingPlayers(p);
        }
        /** Moves by {@code v}, stopping at a wall; false if there was one. */
        final boolean go(Vec3 v) { return fly(p, v); }
        private final java.util.ArrayDeque<Vec3> path = new java.util.ArrayDeque<>();
        /**
         * The step to the next point of a drawn path. Their client is a tick or two behind, so a step measured from where the server has
         * them overshoots every time: this goes from point to point, and only makes up what they're really off by.
         */
        final Vec3 along(Vec3 next) {
            if (path.isEmpty()) path.add(p.position());
            Vec3 last = path.getLast(), off = null;
            for (Vec3 been : path) { Vec3 d = been.subtract(p.position()); if (off == null || d.lengthSqr() < off.lengthSqr()) off = d; }
            path.add(next);
            if (path.size() > 4) path.removeFirst();
            return next.subtract(last).add(off.scale(.4));
        }
    }
    static Body body(ServerPlayer p) { return Casts.running(p, Body.class); }
    public static boolean drives(ServerPlayer p) { Body b = body(p); return b != null && b.drives() || SkyhookLift.isLifting(p); }
    static boolean lands(ServerPlayer p) { Body b = body(p); return b != null && b.lands(); }
    static boolean folded(ServerPlayer p) { Body b = body(p); return b != null && b.folded(); }
    /** Drops whatever the body is doing. */
    static void quit(ServerPlayer p) { for (Body b; (b = body(p)) != null; ) b.stop(); FlightDynamicsService.cancelSkyburst(p); FlightDynamicsService.stopBurst(p); FlightService.cancelCyclone(p); }

    static boolean fly(ServerPlayer p, Vec3 v) {
        Vec3 at = p.position(), to = SpeedService.swept(p, v, point -> EntityCarryService.canTravelTo(p, point));
        Vec3 real = to.subtract(at);
        p.resetFallDistance();
        FlightService.setPlayerVelocity(p, real);
        return real.lengthSqr() > v.lengthSqr() * .5;
    }

    /** Straight up a while at an even speed: a beat of air, a stamp's kick, a trampoline. */
    static final class Hop extends Body {
        final Vec3 v; final int ticks; final double keep;
        Hop(ServerPlayer p, Vec3 total, int ticks, double keep) { super(p); this.v = total.scale(1.0 / ticks); this.ticks = ticks; this.keep = keep; Height.lift(p, total.y); }
        @Override boolean lands() { return true; }
        @Override protected boolean tick() {
            // Quick at first, and hanging at the top of it.
            boolean clear = go(v.scale(1.7 - 1.4 * (age - 1) / Math.max(1, ticks - 1)));
            return age < ticks && (clear || age < 3);
        }
        @Override protected void end() { super.end(); FlightService.setPlayerVelocity(p, p.getDeltaMovement().scale(keep)); }
    }
    static void hop(ServerPlayer p, double up, int ticks) { Casts.start(new Hop(p, new Vec3(0, up, 0), ticks, .3)); }

    private static final class Later extends Wind {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }

    /** What wind does by itself: it grows with them. A blow's worth is {@link Height#blow}, and grows with the fall. */
    static float damage(ServerPlayer p, double base) { return (float) (base * NewPowers.grown(level(p)) * (Height.HEIGHT.surging(p) ? 1.35 : 1)); }

    /** Lands a blow worth {@code share} of the fall on one of them, and throws them. The caller says when it's been paid for. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 thrown) {
        Vec3 at = t.getBoundingBox().getCenter();
        boolean stood = t.isAlive();
        Casts.hurt(p, t, damage);
        if (thrown != null && !Casts.boss(t)) StyleHits.shove(t, thrown);
        show(p, Piece.FLIGHT_BLOW, at, at.add(thrown == null || thrown.lengthSqr() < 1e-4 ? new Vec3(0, -1, 0) : thrown.normalize()), Math.clamp(damage / 9, .5, 2), null);
        sound(p, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, (float) Math.clamp(1.3 - damage * .05, .6, 1.3));
        Height.fought(p);
        if (stood && !t.isAlive()) FlightNodes.putDown(p);
    }
    /** Everyone between here and there, once each. The caller pays, once for however many there were. */
    static List<LivingEntity> through(ServerPlayer p, Vec3 from, Vec3 to, double width, double damage, Set<UUID> struck) {
        return through(p, from, to, width, damage, struck, t -> true);
    }
    private static List<LivingEntity> through(ServerPlayer p, Vec3 from, Vec3 to, double width, double damage, Set<UUID> struck, java.util.function.Predicate<LivingEntity> who) {
        List<LivingEntity> hit = new ArrayList<>();
        Vec3 a = from.add(0, .9, 0), b = to.add(0, .9, 0), way = b.subtract(a);
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(width + 1.5), t -> foe(p, t) && !struck.contains(t.getUUID()) && who.test(t))) {
            AABB box = t.getBoundingBox().inflate(width, .4, width);
            if (!box.contains(a) && !box.contains(b) && box.clip(a, b).isEmpty()) continue;
            struck.add(t.getUUID());
            Vec3 dir = way.lengthSqr() < 1e-6 ? forward(p) : way.normalize();
            strike(p, t, damage, dir.multiply(1, .3, 1).scale(.7 + .5 * Height.swift(p)).add(0, .32, 0));
            FlightNodes.passed(p, t, damage);
            hit.add(t);
        }
        return hit;
    }
    /** Flown into: they get the whole fall, and it costs half of it. Nobody means to fly into a cow. */
    static boolean ram(ServerPlayer p, Vec3 from, Vec3 to, Set<UUID> struck) {
        if (through(p, from, to, .5, Height.blow(p), struck, t -> com.jayptucker.heroesevolved.combat.SuperMeter.foe(p, t)).isEmpty()) return false;
        Height.spend(p);
        return true;
    }
    static boolean foe(ServerPlayer p, LivingEntity t) { return StyleHits.hostile(p, t); }
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) { return StyleHits.foes(p, at, radius); }

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    /** Where they'll come down. There's only ever one of them: it goes wherever the last of these says. */
    static void mark(ServerPlayer p, Vec3 at, double radius) { SetPiecePayload.sendSeeded(p.serverLevel(), Piece.FLIGHT_MARK, at.add(0, .06, 0), p.position(), (float) radius, null, 0, -1 - p.getId()); }
    static Vec3 flat(Vec3 v, float yaw) { Vec3 f = v.multiply(1, 0, 1); return f.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, yaw) : f.normalize(); }
    static Vec3 forward(ServerPlayer p) { return flat(p.getLookAngle(), p.getYRot()); }
    static Vec3 centre(ServerPlayer p) { return p.position().add(0, .9, 0); }

    /** How many blocks of air are under them, up to {@code most}. */
    static double above(ServerPlayer p, double most) {
        var hit = p.level().clip(new ClipContext(p.position().add(0, .1, 0), p.position().add(0, -most, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.MISS ? most : Math.max(0, p.getY() - hit.getLocation().y);
    }
    /** The ground straight under a point, or the point itself if there's none in {@code down} blocks. */
    static Vec3 ground(ServerPlayer p, Vec3 at, double down) {
        var hit = p.level().clip(new ClipContext(at.add(0, .6, 0), at.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        return hit.getType() == HitResult.Type.MISS ? at.add(0, -down, 0) : hit.getLocation();
    }
    static boolean loaded(ServerPlayer p, Vec3 at) { return p.level().hasChunkAt(BlockPos.containing(at)); }
    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, centre(p), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    // ---- The world ticking
    public static void tick(MinecraftServer server) {
        Height.HEIGHT.tick(server);
        for (Reserve.Pool pool : Height.HEIGHT.pools()) if (pool.player.isAlive()) { FlightNodes.tick(pool.player); FlightHidden.tick(pool.player); }
        FlightNodes.tickWorld();
    }
    public static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.FLIGHT_ID);
        TalonStyle.STYLE.forget(p); FlightNodes.forget(p); FlightHidden.forget(p); Bursts.forget(p);
        Height.HEIGHT.forget(p);
    }
    public static void clear() { FlightNodes.clear(); FlightHidden.clear(); Bursts.clear(); Height.HEIGHT.clear(); }
}
