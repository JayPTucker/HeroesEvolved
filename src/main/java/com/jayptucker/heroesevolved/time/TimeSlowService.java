package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.events.EclipseService;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Owns the short-lived Time Slow fields created by Time Manipulation users.
 *
 * <p>We deliberately slow individual entity ticks instead of slowing the
 * server itself. Entities update less often and projectiles move a shorter
 * distance each tick, while the rest of the world stays responsive.</p>
 */
public final class TimeSlowService {
    private static final Map<UUID, TimeSlowField> ACTIVE_FIELDS =
            new HashMap<>();

    /** Whether any Between Seconds is running (or not yet cleared away): the cheap question {@link TemporalMobTime#anyoneHeld} asks. */
    public static boolean anyField() { return !ACTIVE_FIELDS.isEmpty(); }

    private TimeSlowService() {
    }

    /**
     * Each field's owner as cast. The player list is asked first; a game-test player or another mod's fake player is never
     * in it, and a field looking only there ended on its first tick. One removed from its world (logged out) is gone.
     */
    private static final Map<UUID, ServerPlayer> OWNERS = new HashMap<>();

    static ServerPlayer owner(MinecraftServer server, UUID id) {
        ServerPlayer listed = server.getPlayerList().getPlayer(id);
        if (listed != null) return listed;
        ServerPlayer kept = OWNERS.get(id);
        return kept != null && !kept.isRemoved() ? kept : null;
    }

    public static void clear() { ACTIVE_FIELDS.clear(); OWNERS.clear(); ProjectileTimeService.releaseInactive(); }

    public static boolean hasActiveField(ServerPlayer player) {
        return ACTIVE_FIELDS.containsKey(player.getUUID());
    }

    public static boolean reaches(ServerPlayer player) {
        return ACTIVE_FIELDS.values().stream().anyMatch(field -> !field.hasEnded() && field.reaches(player.level(), player.position()));
    }

    /** Every live field, for {@link TimeFlow}: each stays where it began. */
    static void describe(MinecraftServer server, java.util.List<TimeFlow.Field> into) {
        for (TimeSlowField field : ACTIVE_FIELDS.values()) {
            if (field.hasEnded()) continue;
            ServerPlayer owner = owner(server, field.ownerId);
            into.add(new TimeFlow.Field(field.ownerId, owner == null ? -1 : owner.getId(), field.dimension, field.center,
                    field.radius(), field.tickInterval, field.follows ? TimeFlow.OWN : TimeFlow.TIMES));
        }
    }

    static int playerSlowInterval(ServerPlayer target) {
        int interval = 1;
        for (TimeSlowField field : ACTIVE_FIELDS.values())
            if (!field.ownerId().equals(target.getUUID()) && !TemporalSharing.movesWith(field.ownerId, target) && !field.hasEnded()
                    && field.reaches(target.level(), target.position()))
                interval = Math.max(interval, field.tickInterval());
        return interval;
    }

    /** The id of Between Seconds' stamina drain. */
    public static final String DRAIN = "time_slow";
    private static final int HELD_TICKS = 20 * 60 * 10;

    /**
     * Between Seconds held at a tier, as scenes, previews and tests start it: at the slowest speed that tier's first
     * Power Level has opened (Slow at tier 1, Slower at 2, Slowest from 3).
     */
    public static void hold(ServerPlayer player, int tier) {
        int powerLevel = com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(tier);
        hold(player, TimeGeometry.deepest(powerLevel), TimeGeometry.speeds(powerLevel));
    }

    /**
     * Between Seconds as the key starts it (Trello #271): at {@code speed} (an index into
     * {@link TimeGeometry#SPEED_INTERVALS}), with {@code speeds} of them open to the mouse wheel. It lasts while the
     * traveller pays for it ({@link #drainPerSecond}, by speed), until the key is pressed again or the stamina runs out,
     * and holds recovery meanwhile. {@link #start} keeps the fixed-length field the awakening reflex uses.
     */
    public static void hold(ServerPlayer player, int speed, int speeds) {
        start(player, TimeGeometry.interval(speed), HELD_TICKS, true);
        TimeSlowField field = ACTIVE_FIELDS.get(player.getUUID());
        if (field != null) { field.speed = Math.clamp(speed, 0, speeds - 1); field.speeds = Math.max(1, speeds); }
        SpaceTimeSkills.stillWorldStarted(player); // Still Point's free folds
        drain(player, speed);
    }

    /** Slow air that goes where they go, {@code reach} blocks round them: no still of them, no price by the second, no blocks to thicken. */
    static void carry(ServerPlayer player, int tickInterval, double reach, int ticks) {
        stop(player);
        OWNERS.put(player.getUUID(), player);
        TimeSlowField field = new TimeSlowField(player.getUUID(), player.level().dimension(), player.position(), ticks, tickInterval, false);
        field.reach = reach;
        field.follows = true;
        ACTIVE_FIELDS.put(player.getUUID(), field);
        TimeFlow.regather();
        TemporalVoiceState.publish(player.getServer());
    }
    /** Whether their slowed time is the kind that goes with them. */
    public static boolean carried(ServerPlayer player) { TimeSlowField f = ACTIVE_FIELDS.get(player.getUUID()); return f != null && f.follows; }

    private static void drain(ServerPlayer player, int speed) {
        // Cracked time (TimeCrack) makes it dearer.
        com.jayptucker.heroesevolved.energy.StaminaDrain.start(player, DRAIN, drainPerSecond(speed) * TimeCrack.slowCost(player.getServer()), true, () -> {
            if (!hasActiveField(player)) return;
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.slowed_out"), true);
            stop(player);
        });
    }

    /**
     * Stamina a second to hold a speed: 3 for Slow, 4 for Slower, 5 for Slowest. The table's {@code time_slow} drain is
     * the Slowest's, so a server that reprices it moves all three in proportion.
     */
    public static double drainPerSecond(int speed) {
        int i = Math.clamp(speed, 0, TimeGeometry.SPEED_DRAINS.length - 1);
        double slowest = TimeGeometry.SPEED_DRAINS[TimeGeometry.SPEED_DRAINS.length - 1];
        return com.jayptucker.heroesevolved.ability.PowerBalance.drain(DRAIN, slowest) * TimeGeometry.SPEED_DRAINS[i] / slowest;
    }

    /** The speed a traveller's own held field runs at (an index into the speeds), or -1 with none held. */
    public static int speed(ServerPlayer player) {
        TimeSlowField field = ACTIVE_FIELDS.get(player.getUUID());
        return field == null || !field.held || field.hasEnded() ? -1 : field.speed;
    }

    /** How many speeds the traveller's held field may move between (0 with none held). */
    public static int speeds(ServerPlayer player) {
        TimeSlowField field = ACTIVE_FIELDS.get(player.getUUID());
        return field == null || !field.held || field.hasEnded() ? 0 : field.speeds;
    }

    /**
     * One notch of the mouse wheel while the traveller holds Between Seconds: {@code direction} -1 lets time run a step
     * faster (toward Slow), +1 slows it a step further (toward Slowest), within the speeds they have. Everything the
     * field holds takes the new rate on its next tick, and the drain follows. Returns whether the speed changed.
     */
    public static boolean shift(ServerPlayer player, int direction) {
        TimeSlowField field = ACTIVE_FIELDS.get(player.getUUID());
        if (field == null || !field.held || field.hasEnded() || direction == 0) return false;
        int next = Math.clamp(field.speed + Integer.signum(direction), 0, field.speeds - 1);
        if (next == field.speed) return false;
        field.speed = next;
        field.tickInterval = TimeGeometry.interval(next);
        drain(player, next);
        TimeFlow.regather();
        TemporalVoiceState.publish(player.getServer());
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.speed",
                net.minecraft.network.chat.Component.translatable("time.heroesevolved.speed." + TimeGeometry.SPEED_NAMES[next]),
                field.tickInterval, String.format("%.0f", drainPerSecond(next) * TimeCrack.slowCost(player.getServer())
                        * com.jayptucker.heroesevolved.ability.PowerBalance.costScale())), true);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), net.minecraft.sounds.SoundSource.PLAYERS,
                .5F, next > 0 ? .7F - next * .1F : .9F);
        return true;
    }

    public static void stop(ServerPlayer player) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, DRAIN);
        TimeSlowField field = ACTIVE_FIELDS.remove(player.getUUID());
        OWNERS.remove(player.getUUID());
        TimeFlow.regather();

        if (field != null) {
            ProjectileTimeService.releaseInactive();
            TimeVeil.end(player, TimeVeil.SLOW);
            TemporalVoiceState.publish(player.getServer());
        }
    }

    /** The fixed-length field of the awakening reflex and of scenes: at the slowest speed {@code tier} has opened. */
    public static void start(ServerPlayer player, int tier) {
        int speed = TimeGeometry.deepest(com.jayptucker.heroesevolved.progression.PowerLevels.levelForTier(tier));
        start(player, TimeGeometry.interval(speed), HeroesEvolvedConfig.COMMON.timeSlowDurationSeconds.get() * 20, false);
        TimeSlowField field = ACTIVE_FIELDS.get(player.getUUID());
        if (field != null) field.speed = speed;
    }

    private static void start(ServerPlayer player, int tickInterval, int durationTicks, boolean held) {
        ServerLevel level = player.serverLevel();
        // From now on everyone else sees a still figure where the traveller stood (before any effect gives them away).
        TimeVeil.begin(player, TimeVeil.Style.TIME, TimeVeil.SLOW);

        // No sound from here: everyone the field reaches hears slowed time start, hum and end on their own client
        // (client/sound/TimeSlowLoop), for manual use and forced awakening alike.

        com.jayptucker.heroesevolved.effects.AbilityEffects.at(player, com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TEMPORAL_FIELD, TimeFlow.radius());
        TimeFlow.regather();
        OWNERS.put(player.getUUID(), player);
        ACTIVE_FIELDS.put(
                player.getUUID(),
                new TimeSlowField(
                        player.getUUID(),
                        level.dimension(),
                        player.position(),
                        durationTicks,
                        tickInterval,
                        held
                )
        );
        TemporalVoiceState.publish(player.getServer());
    }

    /**
     * Advances each field's explicit ten-second timer. Field state is
     * intentionally in memory only, so a server restart cannot leave time
     * permanently slowed in a saved world.
     */
    public static void tick(MinecraftServer server) {
        Iterator<TimeSlowField> iterator = ACTIVE_FIELDS.values().iterator();

        while (iterator.hasNext()) {
            TimeSlowField field = iterator.next();
            ServerLevel level = server.getLevel(field.dimension());
            ServerPlayer owner = owner(server, field.ownerId());

            // Matches Time Stop: an Eclipse suppresses active fields too.
            boolean hasEnded = level == null
                    || owner == null
                    || !owner.isAlive() || owner.level() != level || !SpaceTimeService.wields(owner)
                    || com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(owner)
                    || EclipseService.arePowersSuppressed(owner)
                    || field.advanceTimer();

            if (hasEnded) {
                iterator.remove();
                OWNERS.remove(field.ownerId());

                if (owner != null) {
                    TimeVeil.end(owner, TimeVeil.SLOW);
                    com.jayptucker.heroesevolved.energy.StaminaDrain.stop(owner, DRAIN);
                }
            } else if (field.follows) {
                if (field.center.distanceToSqr(owner.position()) > .25 || level.getGameTime() % 5 == 0) { field.center = owner.position(); TimeFlow.regather(); }
            } else {
                // The field stays where it began: the traveller may walk out of it, and anyone may walk in.
                if (level.getGameTime() % 10 != 0) continue;
                // Its edge stays visible while it lasts.
                TimeVeil.showField(owner, level, com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TIME_SLOW_PULSE,
                        field.center(), TimeFlow.radius());
                if (field.held) {
                    double rate = com.jayptucker.heroesevolved.energy.StaminaDrain.rate(owner);
                    int seconds = rate <= 0 ? 0 : (int) (com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(owner) / rate);
                    // The speed's name and rate; the wheel's hint only when there is another speed to go to.
                    owner.displayClientMessage(net.minecraft.network.chat.Component.translatable(field.speeds > 1
                                    ? "time.heroesevolved.slowed_held_speeds" : "time.heroesevolved.slowed_held",
                            String.format("%.0f", rate), seconds,
                            net.minecraft.network.chat.Component.translatable("time.heroesevolved.speed." + TimeGeometry.SPEED_NAMES[field.speed]),
                            field.tickInterval), true);
                } else owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.slowed", (field.remainingTicks + 19) / 20), true);
                // Slowed time takes on a faded, sepia warmth for anyone in it (server-wide, TimeVeil tints every screen instead).
                if (!TimeFlow.serverWide()) TimeVeil.tint(level, field.center(), TimeFlow.radius(), 0x30806030);
            }
        }

    }

    /**
     * Returns true on all but one tick in the field's level-based interval.
     * Cancelling those entity ticks slows AI, falling blocks, item entities,
     * and other non-projectile entities at the field's current mastery level.
     */
    public static int mobInterval(Entity entity) {
        TimeSlowField field = getContainingField(entity, entity.position());
        return field == null ? 1 : field.tickInterval();
    }

    public static boolean shouldSkipEntityTick(Entity entity) {
        if (entity instanceof Player || entity instanceof Projectile || !(entity.level() instanceof ServerLevel level)) {
            return false;
        }

        TimeSlowField field = getContainingField(entity, entity.position());

        if (field == null) {
            return false;
        }

        int interval = field.tickInterval();
        long gameTime = level.getGameTime();

        // Staggering entities prevents every delayed entity from updating on
        // one expensive server tick while keeping each at the same slow rate.
        return Math.floorMod(entity.getId(), interval)
                != Math.floorMod(gameTime, interval);
    }

    static int projectileInterval(Projectile shot, Vec3 end) {
        TimeSlowField field = getContainingField(shot, end);
        return field == null ? ProjectileTimeService.NORMAL : field.tickInterval();
    }

    static boolean controlsShot(ServerPlayer player, Projectile shot, Vec3 end) {
        TimeSlowField field = ACTIVE_FIELDS.get(player.getUUID());
        return field != null && !field.hasEnded() && field.crosses(shot.level(), shot.position(), end);
    }

    private static TimeSlowField getContainingField(Entity entity, Vec3 end) {
        TimeSlowField strongestField = null;

        for (TimeSlowField field : ACTIVE_FIELDS.values()) {
            if (field.ownerId().equals(entity.getUUID()) || entity.isSpectator()
                    || TemporalSharing.movesWith(field.ownerId, entity)
                    || TemporalMobTime.perceives(entity)
                    // Whatever the traveller carries moves with them.
                    || field.ownerId().equals(entity.getRootVehicle().getUUID())
                    || com.jayptucker.heroesevolved.speed.SpeedService.outrunsTime(entity)
                    || field.hasEnded()) {
                continue;
            }

            // Whoever keeps their own time (Sylar) is asked last: a second after it reaches them they step into it.
            if (field.crosses(entity.level(), entity.position(), end) && !OwnClock.loose(entity, field, field.ownerId())) {
                if (strongestField == null
                        || field.tickInterval()
                        > strongestField.tickInterval()) {
                    strongestField = field;
                }
            }
        }

        return strongestField;
    }

    private static final class TimeSlowField {
        private final UUID ownerId;
        private final ResourceKey<Level> dimension;
        /** Where it began; it stays there until it ends, unless it is slow air they carry ({@link #carry}). */
        private Vec3 center;
        private double reach;
        private boolean follows;
        private int remainingTicks;
        /** One tick in this many; the mouse wheel changes it while the field is held. */
        private int tickInterval;
        private final boolean held;
        /** The speed it runs at and how many the traveller may move between (Trello #271). */
        private int speed, speeds = 1;

        private double radius() { return follows ? reach : TimeFlow.radius(); }

        private boolean reaches(Level level, Vec3 at) {
            return follows ? level.dimension().equals(dimension) && at.distanceToSqr(center) <= reach * reach
                    : TimeFlow.reaches(dimension, center, TimeFlow.radius(), level, at);
        }

        private boolean crosses(Level level, Vec3 start, Vec3 end) {
            return follows ? reaches(level, start) || reaches(level, end) : TimeFlow.crosses(dimension, center, TimeFlow.radius(), level, start, end);
        }

        private TimeSlowField(
                UUID ownerId,
                ResourceKey<Level> dimension,
                Vec3 center,
                int remainingTicks,
                int tickInterval,
                boolean held
        ) {
            this.held = held;
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.center = center;
            this.remainingTicks = remainingTicks;
            this.tickInterval = tickInterval;
        }

        private UUID ownerId() {
            return ownerId;
        }

        private ResourceKey<Level> dimension() {
            return dimension;
        }

        private Vec3 center() {
            return center;
        }

        private boolean advanceTimer() {
            remainingTicks--;
            return hasEnded();
        }

        private boolean hasEnded() {
            return remainingTicks <= 0;
        }

        private int tickInterval() {
            return tickInterval;
        }
    }
}
