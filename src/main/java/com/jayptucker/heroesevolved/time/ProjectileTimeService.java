package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.network.TemporalCatchStatePayload;
import com.jayptucker.heroesevolved.network.TemporalProjectilePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** One velocity and gravity snapshot per projectile, even when time fields overlap. */
public final class ProjectileTimeService {
    public static final int STOPPED = -1, NORMAL = 0;
    /** No shot in bent time ever travels faster than this many blocks a tick, so it can always be seen and caught. */
    public static final double CATCH_SPEED = .4;
    /**
     * A shot faster than this many blocks a tick (a bullet, a full-draw arrow) counts as flying at it before the field
     * slows it, or a bullet slowed by the field's rate alone would still cross a field in seconds.
     */
    public static final double SHOT_CEILING = 2.0;
    private static final ResourceLocation TACZ_BULLET = ResourceLocation.fromNamespaceAndPath("tacz", "bullet");
    private static final Map<Projectile, State> SHOTS = new HashMap<>();
    private static final Set<UUID> CATCHERS = new HashSet<>();

    private ProjectileTimeService() {}

    private static final class State {
        final boolean noGravity;
        final boolean ballistic;
        Vec3 fullVelocity;
        Vec3 appliedVelocity;
        Vec3 start;
        int interval;
        int movementTicks;
        double scale;

        State(Projectile shot) {
            noGravity = com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.without(shot);
            fullVelocity = shot.getDeltaMovement();
            ballistic = isTaczBullet(shot);
        }
    }

    public static boolean isTaczBullet(Projectile shot) {
        return TACZ_BULLET.equals(BuiltInRegistries.ENTITY_TYPE.getKey(shot.getType()));
    }

    static boolean beforeTick(Projectile shot) {
        State state = SHOTS.get(shot);
        Vec3 velocity = state == null ? shot.getDeltaMovement() : state.fullVelocity;
        int interval = interval(shot, velocity);
        if (interval == NORMAL) {
            if (state != null) release(shot, state);
            return false;
        }
        if (state == null && velocity.lengthSqr() < 1e-8 && interval != STOPPED) return false;
        if (state == null) {
            state = new State(shot);
            SHOTS.put(shot, state);
        }
        double scale = scale(velocity.length(), interval);
        Vec3 motion = interval == STOPPED ? Vec3.ZERO : velocity.scale(scale);
        boolean changed = state.interval != interval || !motion.equals(state.appliedVelocity);
        if (state.interval != interval) state.movementTicks = 0;
        state.interval = interval;
        state.scale = scale;
        state.appliedVelocity = motion;
        state.start = shot.position();
        shot.setNoGravity(true);
        shot.setDeltaMovement(motion);
        // TACZ ages rounds through tickCount, even though a stopped entity does not run its tick method.
        boolean partial = interval != STOPPED && (state.movementTicks + 1) * scale < 1;
        if (state.ballistic && (interval == STOPPED || partial))
            shot.tickCount = Math.max(0, shot.tickCount - 1);
        // And an explosive round's fuse counts the ticks it runs: a slowed one burns only as the round covers a full tick.
        if (state.ballistic && partial) com.jayptucker.heroesevolved.weapons.PowerWeapons.holdFuse(shot);
        if (changed) sync(shot, state);
        return interval == STOPPED;
    }

    public static void afterTick(Projectile shot) {
        State state = SHOTS.get(shot);
        if (state == null || state.interval == STOPPED) return;
        if (shot.isRemoved()) {
            SHOTS.remove(shot);
            return;
        }
        Vec3 motion = shot.getDeltaMovement();
        if (shot instanceof AbstractArrow
                && shot.position().distanceToSqr(state.start) < 1e-9) {
            // An arrow embedded in a block must stay embedded when time resumes.
            state.fullVelocity = Vec3.ZERO;
            release(shot, state);
            return;
        }
        if (++state.movementTicks * state.scale >= 1) {
            state.movementTicks = 0;
            if (!state.ballistic) state.fullVelocity = motion.scale(1 / state.scale);
        }
        // TACZ applies its own gravity every tick. Keep the controlled travel velocity between ticks.
        if (state.ballistic) shot.setDeltaMovement(state.appliedVelocity);
    }

    /**
     * The share of its own velocity a shot keeps in a field of {@code interval} (0 stopped): its speed, counted at most
     * {@link #SHOT_CEILING}, slowed by the field's rate like everything else in it, and never above {@link #CATCH_SPEED}.
     * The ceiling once replaced the field's rate instead of stacking with it, so a bullet crossed every field at
     * {@link #CATCH_SPEED} whatever its level, while creatures and players there went seven to twenty times slower.
     */
    public static double scale(double speed, int interval) {
        if (interval == STOPPED) return 0;
        if (interval <= 1 || speed < 1e-8) return 1;
        return Math.min(Math.min(speed, SHOT_CEILING) / interval, CATCH_SPEED) / speed;
    }

    /** How many blocks a tick a shot flying at {@code speed} travels in a field of {@code interval}. */
    public static double slowedSpeed(double speed, int interval) { return speed * scale(speed, interval); }

    private static int interval(Projectile shot, Vec3 velocity) {
        Vec3 end = shot.position().add(velocity);
        if (TimeStopService.stopsProjectile(shot, end) || com.jayptucker.heroesevolved.signal.SignalFight.holds(shot, end)) return STOPPED;
        return Math.max(Math.max(AdvancedTechniques.projectileInterval(shot, end), com.jayptucker.heroesevolved.redshift.SlowLight.shotInterval(shot, end)),
                TimeSlowService.projectileInterval(shot, end));
    }

    /** A fast shot must also slow if its next normal step would cross a field. */
    public static boolean canCatch(ServerPlayer player, Projectile shot) {
        State state = SHOTS.get(shot);
        if (!canCatchInTime(player) || state == null
                || shot instanceof AbstractArrow arrow && ((com.jayptucker.heroesevolved.mixin.ArrowAccess) arrow).heroes$inGround()
                || state.interval != STOPPED && state.fullVelocity.lengthSqr() < 1e-8) return false;
        Vec3 end = shot.position().add(state.fullVelocity);
        return TimeSlowService.controlsShot(player, shot, end) || TimeStopService.controlsShot(player, shot, end)
                || AdvancedTechniques.controlsShot(player, shot, end);
    }

    /**
     * A shot was turned aside ({@code mixin/ProjectileDeflectMixin}): a player batting a fireball back, say. Its new
     * heading becomes the one the slow keeps, so the next tick slows it on its way out instead of putting it back on
     * course at the player.
     */
    public static void deflected(Projectile shot) {
        State state = SHOTS.get(shot);
        if (state == null) return;
        state.fullVelocity = shot.getDeltaMovement();
        state.movementTicks = 0;
    }

    /** Somebody's hand on a shot that hangs in stopped time: it goes {@code way} when time does, as fast as it was going. */
    static boolean turn(Projectile shot, Vec3 way) {
        State state = SHOTS.get(shot);
        if (state == null || state.interval != STOPPED || way.lengthSqr() < 1e-6) return false;
        state.fullVelocity = way.normalize().scale(Math.max(.6, state.fullVelocity.length()));
        state.movementTicks = 0;
        float yaw = (float) Math.toDegrees(Math.atan2(state.fullVelocity.x, state.fullVelocity.z)), pitch = (float) Math.toDegrees(Math.atan2(state.fullVelocity.y, state.fullVelocity.horizontalDistance()));
        shot.setYRot(yaw); shot.setXRot(pitch); shot.yRotO = yaw; shot.xRotO = pitch;
        sync(shot, state);
        return true;
    }

    public static boolean isInFlight(Projectile shot) {
        State state = SHOTS.get(shot);
        return (state == null ? shot.getDeltaMovement() : state.fullVelocity).lengthSqr() > .0025;
    }

    /** Keeps the original velocity and the slowed velocity on the same heading when a shot crosses a breach. */
    public static void throughBreach(Projectile from, Projectile to, UnaryOperator<Vec3> turn) {
        State state = SHOTS.remove(from);
        if (state != null) {
            state.fullVelocity = turn.apply(state.fullVelocity);
            state.appliedVelocity = to.getDeltaMovement();
            state.start = to.position();
            SHOTS.put(to, state);
        }
        PacketDistributor.sendToPlayersTrackingEntity(to, new TemporalProjectilePayload(to.getId(),
                state == null ? NORMAL : state.interval, to.position(), to.getDeltaMovement(),
                (state == null ? to.getDeltaMovement() : state.fullVelocity).normalize(), true));
    }

    private static boolean canCatchInTime(ServerPlayer player) {
        boolean timeField = TimeSlowService.hasActiveField(player) || TimeStopService.hasActiveField(player);
        return (timeField && SpaceTimeService.awakened(player) || SpeedService.awakened(player) && AdvancedTechniques.perceiving(player))
                && PowerRules.canAct(player);
    }

    public static void tick(MinecraftServer server) {
        SHOTS.keySet().removeIf(Projectile::isRemoved);
        CATCHERS.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean active = canCatchInTime(player);
            boolean changed = active ? CATCHERS.add(player.getUUID()) : CATCHERS.remove(player.getUUID());
            if (changed) PacketDistributor.sendToPlayer(player, new TemporalCatchStatePayload(active));
        }
    }

    public static void sendToTracker(ServerPlayer player, Projectile shot) {
        State state = SHOTS.get(shot);
        if (state != null) PacketDistributor.sendToPlayer(player, new TemporalProjectilePayload(shot.getId(), state.interval,
                shot.position(), state.appliedVelocity, state.fullVelocity.normalize(), false));
    }

    public static void releaseInactive() {
        for (var entry : Map.copyOf(SHOTS).entrySet())
            if (interval(entry.getKey(), entry.getValue().fullVelocity) == NORMAL) release(entry.getKey(), entry.getValue());
    }

    public static void clear() {
        Map.copyOf(SHOTS).forEach(ProjectileTimeService::release);
        CATCHERS.clear();
    }

    private static void release(Projectile shot, State state) {
        SHOTS.remove(shot);
        shot.setNoGravity(state.noGravity);
        shot.setDeltaMovement(state.fullVelocity);
        if (!shot.isRemoved()) sync(shot, state);
    }

    private static void sync(Projectile shot, State state) {
        boolean active = SHOTS.containsKey(shot);
        PacketDistributor.sendToPlayersTrackingEntity(shot, new TemporalProjectilePayload(shot.getId(),
                active ? state.interval : NORMAL, shot.position(), shot.getDeltaMovement(), state.fullVelocity.normalize(), false));
    }
}
