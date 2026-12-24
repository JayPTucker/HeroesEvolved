package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative, local Time Stop fields. The server itself keeps
 * running, so energy, networking, and players outside the field remain safe.
 */
public final class TimeStopService {
    private static final Map<UUID, TimeStopField> ACTIVE_FIELDS =
            new HashMap<>();

    /** Whether any Still World is running (or not yet cleared away): the cheap question {@link TemporalMobTime#anyoneHeld} asks. */
    public static boolean anyField() { return !ACTIVE_FIELDS.isEmpty(); }

    // Hits landed on frozen creatures by the field's owner. Nothing moves
    // while time is stopped, so the force waits and lands all at once.
    private static final Map<UUID, StoredImpact> STORED_IMPACTS = new HashMap<>();
    /** How deep we are in landing stored blows: a blow can kill, and a death can let more go (reentrant). */
    private static int releasingImpacts;

    private TimeStopService() {
    }

    /**
     * Holds damage the field's owner deals to a frozen creature until time
     * resumes, the way Hiro strikes a frozen opponent and every blow lands
     * the instant time restarts.
     *
     * @return true if the damage was stored and must not apply now
     */
    public static boolean storeImpact(
            net.minecraft.world.entity.LivingEntity target,
            net.minecraft.world.damagesource.DamageSource source,
            float amount
    ) {
        if (releasingImpacts > 0
                || !(target.level() instanceof ServerLevel level)
                || !(source.getEntity() instanceof ServerPlayer attacker)) {
            return false;
        }

        // Freeze, an open hand, a seal and a taken second all store their holder's blows the same way.
        TimeStopField field = getContainingField(target, level);
        boolean held = field != null && field.ownerId().equals(attacker.getUUID())
                || attacker.getUUID().equals(SpaceTimeService.holder(target));
        if (!held) {
            return false;
        }

        StoredImpact impact = STORED_IMPACTS.computeIfAbsent(
                target.getUUID(),
                ignored -> new StoredImpact(target, attacker.getUUID())
        );
        impact.damage = Math.min(SpaceTimeSkills.storeCap(attacker, target), impact.damage + amount);
        impact.compound = SpaceTimeSkills.has(attacker, SpaceTimeSkills.COMPOUND);
        impact.hits = Math.min(8, impact.hits + 1);
        impact.push = impact.push.add(attacker.getLookAngle().scale(0.35D));

        // A frozen ripple marks each blow waiting to land.
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT,
                target.getX(), target.getY() + target.getBbHeight() * 0.6D,
                target.getZ(), Math.min(20, 6 + impact.hits * 2), 0.25D, 0.3D, 0.25D, 0.0D);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT,
                SoundSource.PLAYERS, 0.7F, 0.5F + impact.hits * 0.1F);
        return true;
    }

    /** Whether stored blows are landing right now: they aren't touches of their own ({@link Seconds}). */
    static boolean landing() { return releasingImpacts > 0; }

    private static void releaseImpacts(MinecraftServer server, UUID ownerId) {
        release(server, ownerId, null);
    }

    /** Has this owner stored blows on this creature? */
    public static boolean hasStored(UUID ownerId, Entity target) {
        StoredImpact impact = STORED_IMPACTS.get(target.getUUID());
        return impact != null && impact.ownerId.equals(ownerId);
    }

    /**
     * Lands the blows {@code ownerId} stored: on one creature, or (null) on every creature they no longer hold, as Still
     * World ends. Compound Interest grows them by a tenth for each one stored.
     */
    public static void release(MinecraftServer server, UUID ownerId, Entity only) {
        ServerPlayer owner = owner(server, ownerId);
        // Take them out first, then land them: a blow can kill, and a death lets go of what the dead held (another release).
        java.util.List<StoredImpact> landing = new java.util.ArrayList<>();
        var iterator = STORED_IMPACTS.values().iterator();
        while (iterator.hasNext()) {
            StoredImpact impact = iterator.next();
            if (!impact.ownerId.equals(ownerId)) {
                continue;
            }
            if (only != null ? impact.target != only : ownerId.equals(SpaceTimeService.holder(impact.target))) {
                continue;
            }
            iterator.remove();
            landing.add(impact);
        }
        releasingImpacts++;
        try {
            for (StoredImpact impact : landing) {
                var target = impact.target;
                if (target.isRemoved() || !target.isAlive()
                        || !(target.level() instanceof ServerLevel level)) {
                    continue;
                }

                target.invulnerableTime = 0;
                target.hurt(owner == null
                        ? level.damageSources().magic()
                        : owner.damageSources().playerAttack(owner),
                        impact.damage * SpaceTimeSkills.compound(impact.compound, impact.hits));
                // The stopped clock round them cracks and its hands race on as every blow lands at once.
                TimeGeometry.show(level, com.jayptucker.heroesevolved.styles.Piece.TIME_RELEASE, target.position(),
                        target.getEyePosition(), impact.hits, target);
                double pushLength = Math.min(3.0D, impact.push.length());
                Vec3 push = impact.push.lengthSqr() < 0.0001D
                        ? Vec3.ZERO
                        : impact.push.normalize().scale(pushLength);
                target.setDeltaMovement(push.add(0.0D, 0.2D + pushLength * 0.1D, 0.0D));
                target.hurtMarked = true;

                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                        target.getX(), target.getY() + target.getBbHeight() * 0.6D,
                        target.getZ(), Math.min(40, 10 + impact.hits * 4),
                        0.3D, 0.4D, 0.3D, 0.4D);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                        target.getX(), target.getY() + target.getBbHeight() * 0.6D,
                        target.getZ(), Math.min(6, impact.hits), 0.3D, 0.3D, 0.3D, 0.0D);
                level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT,
                        SoundSource.PLAYERS, 1.0F, 0.8F);
            }
        } finally {
            releasingImpacts--;
        }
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

    public static void clear() { ACTIVE_FIELDS.clear(); OWNERS.clear(); ProjectileTimeService.releaseInactive(); STORED_IMPACTS.clear(); }

    /** How many ticks {@code player}'s Freeze has left, or -1 (game tests). */
    static int remaining(ServerPlayer player) {
        TimeStopField field = ACTIVE_FIELDS.get(player.getUUID());
        return field == null ? -1 : field.remainingTicks;
    }

    public static boolean hasActiveField(ServerPlayer player) {
        return ACTIVE_FIELDS.containsKey(player.getUUID());
    }

    /** Whether {@code owner} holds time stopped (by id, for a guest's veil). */
    static boolean holds(UUID owner) { return ACTIVE_FIELDS.containsKey(owner); }

    /** Field coverage, including its owner and companions, for the voice-thread snapshot. */
    public static boolean reaches(ServerPlayer player) {
        return ACTIVE_FIELDS.values().stream().anyMatch(field -> !field.hasEnded() && field.reaches(player.level(), player.position()));
    }

    /** Every live field, for {@link TimeFlow}: stopped, and fixed where it began. */
    static void describe(MinecraftServer server, java.util.List<TimeFlow.Field> into) {
        for (TimeStopField field : ACTIVE_FIELDS.values()) {
            if (field.hasEnded() || field.paused) continue;
            ServerPlayer owner = owner(server, field.ownerId());
            into.add(new TimeFlow.Field(field.ownerId(), owner == null ? -1 : owner.getId(), field.dimension(), field.center(),
                    field.radius(), 0, field.reach > 0 ? TimeFlow.OWN : TimeFlow.TIMES));
        }
    }

    public static boolean isStopped(Entity entity) {
        return SpaceTimeService.isSuspended(entity) || entity.level() instanceof ServerLevel level && getContainingField(entity, level) != null;
    }

    public static void start(ServerPlayer player, int powerLevel) { start(player, powerLevel, false); }

    /** The id of Still World's stamina drain in {@link com.jayptucker.heroesevolved.energy.StaminaDrain}. */
    public static final String DRAIN = "time_stop";
    /** A held Still World has no clock of its own; this only guards against a field that is never paid for. */
    private static final int HELD_TICKS = 20 * 60 * 10;

    /**
     * Still World as the key starts it: time stays stopped for as long as the traveller pays for it, until the key is
     * pressed again or the stamina runs out. It drains {@link #drainPerSecond} and holds stamina recovery while it
     * lasts. {@link #start} keeps the old fixed-length stop for scenes and tests.
     */
    public static void hold(ServerPlayer player, int powerLevel, boolean carryCompanion) {
        start(player, powerLevel, carryCompanion, HELD_TICKS, true);
        if (ACTIVE_FIELDS.get(player.getUUID()) != null) ACTIVE_FIELDS.get(player.getUUID()).tier = powerLevel;
        drain(player, powerLevel, false);
    }

    private static void drain(ServerPlayer player, int powerLevel, boolean free) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.start(player, DRAIN, free ? 0 : drainPerSecond(powerLevel), true, () -> {
            if (!hasActiveField(player)) return;
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.stopped_out"), true);
            stop(player);
        });
    }

    /** Stamina a second to hold time still: 12 at Level 6, 10 at Level 10, 8 at Level 15 (the table's {@code drain}). */
    public static double drainPerSecond(int powerLevel) {
        double base = com.jayptucker.heroesevolved.ability.PowerBalance.drain(DRAIN, 12);
        return base * switch (Math.clamp(powerLevel, 3, 5)) { case 3 -> 1.0; case 4 -> 5.0 / 6.0; default -> 2.0 / 3.0; };
    }

    public static void start(ServerPlayer player, int powerLevel, boolean carryCompanion) {
        start(player, powerLevel, carryCompanion, durationSecondsForLevel(powerLevel) * 20, false);
    }

    private static void start(ServerPlayer player, int powerLevel, boolean carryCompanion, int ticks, boolean held) {
        ServerLevel level = player.serverLevel();
        // Cracked time (TimeCrack): it gives out early.
        boolean cracked = TimeCrack.cracked(player.getServer());
        if (cracked) ticks = held ? Math.min(ticks, TimeGeometry.CRACKED_HOLD) : Math.max(20, (int) (ticks * TimeGeometry.CRACKED_SHORT));
        UUID companion = carryCompanion ? level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                player.getBoundingBox().inflate(TimeGeometry.COMPANY_TOUCH), e -> SpaceTimeService.takes(player, e))
                .stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .map(Entity::getUUID).orElse(null) : null;
        // The field first, so the veil knows who it freezes: they see the traveller held still where they stood, while
        // anyone outside it (kept to an area) watches them go on moving.
        TimeFlow.regather();
        OWNERS.put(player.getUUID(), player);
        ACTIVE_FIELDS.put(
                player.getUUID(),
                new TimeStopField(
                        player.getUUID(),
                        level.dimension(),
                        player.position(),
                        ticks, companion, held
                )
        );
        ACTIVE_FIELDS.get(player.getUUID()).cracked = cracked;
        if (held && TimeMoves.has(player, "held_breath")) ACTIVE_FIELDS.get(player.getUUID()).reach = Holds.HELD_BREATH;
        TimeVeil.begin(player, TimeVeil.Style.TIME, TimeVeil.STOP);

        playTemporalCue(level, player.position(), player);

        if (companion != null) TemporalStoryService.reach(player, TemporalStoryService.RESCUE);
        com.jayptucker.heroesevolved.effects.AbilityEffects.at(player,
                com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TEMPORAL_FIELD, ACTIVE_FIELDS.get(player.getUUID()).radius());
        SpaceTimeSkills.stillWorldStarted(player);
        if (companion != null && level.getEntity(companion) instanceof ServerPlayer other) TemporalSharing.include(player, other);
        TemporalVoiceState.publish(player.getServer());
    }

    /**
     * The first stop, which nobody chose: when someone near a dormant traveller is about to die, time stops
     * round <em>them</em> (the field is centred on whoever is in danger) for {@code ticks}, whatever the
     * traveller's level. Blows the traveller lands meanwhile are stored and land when it ends, as in Still World.
     */
    public static void awaken(ServerPlayer player, Vec3 center, int ticks) {
        TimeFlow.regather();
        OWNERS.put(player.getUUID(), player);
        ACTIVE_FIELDS.put(player.getUUID(), new TimeStopField(player.getUUID(), player.serverLevel().dimension(), center,
                ticks, null, false));
        TimeVeil.begin(player, TimeVeil.Style.TIME, TimeVeil.STOP);
        playTemporalCue(player.serverLevel(), center, player);
        com.jayptucker.heroesevolved.effects.AbilityEffects.send(player.serverLevel(),
                com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TEMPORAL_FIELD, center, center.add(0, 1, 0),
                TimeFlow.radius());
        TemporalVoiceState.publish(player.getServer());
    }

    // ---- The Thirteenth Hour: stopped for as long as its owner keeps going (time/ThirteenthHour)

    /** Begins one, {@code reach} blocks round its owner wherever they go. It has no veil: everybody left out of it sees them run. */
    static void strike(ServerPlayer player, double reach) {
        stop(player);
        OWNERS.put(player.getUUID(), player);
        TimeStopField field = new TimeStopField(player.getUUID(), player.serverLevel().dimension(), player.position(), HELD_TICKS, null, false);
        field.reach = reach;
        field.hour = true;
        ACTIVE_FIELDS.put(player.getUUID(), field);
        TimeFlow.regather();
        playTemporalCue(player.serverLevel(), player.position(), player);
        SpaceTimeSkills.stillWorldStarted(player);
        TemporalVoiceState.publish(player.getServer());
    }

    /** Its owner went on, or stood still: everything they hold stops with them moving, and moves (hurt) once they stop. */
    static void keep(ServerPlayer player, boolean going) {
        TimeStopField field = ACTIVE_FIELDS.get(player.getUUID());
        if (field == null || !field.hour) return;
        field.center = player.position();
        if (field.paused == !going) return;
        field.paused = !going;
        TimeFlow.regather();
        if (!going) {
            release(player.getServer(), player.getUUID(), null);
            ProjectileTimeService.releaseInactive();
        }
        TemporalVoiceState.publish(player.getServer());
    }
    /** Whether this player's stopped time is an Hour, and whether it is waiting for them to move. */
    static boolean hour(ServerPlayer player) { TimeStopField f = ACTIVE_FIELDS.get(player.getUUID()); return f != null && f.hour; }
    static boolean paused(ServerPlayer player) { TimeStopField f = ACTIVE_FIELDS.get(player.getUUID()); return f != null && f.paused; }

    /** The dial pays before the body does: a second of it is a second of stopped time, or two with Held Breath. */
    private static void paid(ServerPlayer owner, TimeStopField field) {
        if (!field.held || field.cracked) return;
        boolean free = field.free > 0;
        if (free) field.free--;
        if (field.free <= 0 && Dial.DIAL.one(owner)) field.free = TimeMoves.has(owner, "held_breath") ? 2 * Seconds.SECOND : Seconds.SECOND;
        if (free != field.free > 0 || field.age == 0) drain(owner, field.tier, field.free > 0);
    }

    /** Time cracks (TimeCrack): every Freeze running gives out at once. */
    static void crack(MinecraftServer server) {
        for (UUID id : java.util.List.copyOf(ACTIVE_FIELDS.keySet())) {
            ServerPlayer owner = owner(server, id);
            if (owner != null) stop(owner);
            else ACTIVE_FIELDS.remove(id);
        }
        TimeFlow.regather();
    }

    public static void stop(ServerPlayer player) {
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, DRAIN);
        TimeStopField field = ACTIVE_FIELDS.remove(player.getUUID());
        OWNERS.remove(player.getUUID());
        TimeFlow.regather();

        if (field != null) {
            playTemporalCue(player.serverLevel(), field.center(), player);
            releaseImpacts(player.getServer(), player.getUUID());
            ProjectileTimeService.releaseInactive();
            TimeVeil.end(player, TimeVeil.STOP);
            TemporalVoiceState.publish(player.getServer());
        }
    }

    public static void tick(MinecraftServer server) {
        Iterator<TimeStopField> iterator = ACTIVE_FIELDS.values().iterator();

        while (iterator.hasNext()) {
            TimeStopField field = iterator.next();
            ServerLevel level = server.getLevel(field.dimension());
            ServerPlayer owner = owner(server, field.ownerId());

            boolean hasEnded = level == null
                    || owner == null
                    || !owner.isAlive() || owner.level() != level || !SpaceTimeService.wields(owner)
                    || com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(owner)
                    || EclipseService.arePowersSuppressed(owner)
                    || field.advanceTimer();
            if (!hasEnded) paid(owner, field);

            if (hasEnded) {
                iterator.remove();
                OWNERS.remove(field.ownerId());

                if (level != null && owner != null) {
                    playTemporalCue(level, field.center(), owner);
                }
                releaseImpacts(server, field.ownerId());
                if (owner != null) {
                    TimeVeil.end(owner, TimeVeil.STOP);
                    com.jayptucker.heroesevolved.energy.StaminaDrain.stop(owner, DRAIN);
                }
            } else if (field.hour) {
                continue;
            } else if (field.cracked && level != null && field.age % TimeGeometry.CRACKED_STUTTER_EVERY == TimeGeometry.CRACKED_STUTTER_EVERY - TimeGeometry.CRACKED_STUTTER_TICKS) {
                // A cracked Freeze stutters: for a moment everything it holds moves, with a sound like glass.
                level.playSound(null, field.center().x, field.center().y, field.center().z, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_BREAK,
                        SoundSource.PLAYERS, 1.2F, .5F + level.random.nextFloat() * .2F);
                TimeFlow.regather();
            } else if (level != null && level.getGameTime() % 10 == 0) {
                if (field.free > 0) {
                    int each = TimeMoves.has(owner, "held_breath") ? 2 : 1;
                    owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.stopped_dial",
                            Dial.DIAL.count(owner) * each + (field.free + 19) / 20), true);
                } else if (field.held) {
                    // Held: what's left is however long the stamina lasts.
                    double rate = com.jayptucker.heroesevolved.energy.StaminaDrain.rate(owner);
                    int seconds = rate <= 0 ? 0 : (int) (com.jayptucker.heroesevolved.energy.PlayerEnergyService.getStamina(owner) / rate);
                    owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.stopped_held",
                            String.format("%.0f", rate), seconds), true);
                } else owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("time.heroesevolved.stopped", (field.remainingTicks + 19) / 20), true);
                // The stopped field's edge stays visible while it lasts, to all who aren't frozen in it.
                TimeVeil.showField(owner, level, com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.TIME_STOP_PULSE,
                        field.center(), field.radius());
                // Stopped time looks drained and cold to anyone inside it (server-wide, TimeVeil tints every screen).
                if (!TimeFlow.serverWide()) TimeVeil.tint(level, field.center(), field.radius(), 0x40506A90);
            }
        }

    }

    /**
     * Stops all entity ticking inside an active field except its owner. A
     * projectile additionally receives a zero-velocity packet so clients see
     * it suspended in the air instead of predicting continued movement.
     */
    public static boolean shouldStopEntityTick(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return false;
        }

        if (entity instanceof Projectile projectile) return ProjectileTimeService.beforeTick(projectile);
        return getContainingField(entity, level) != null || SpaceTimeService.isSuspended(entity);
    }

    public static int energyCostForLevel(int powerLevel) {
        return switch (Math.clamp(powerLevel, 3, 5)) {
            case 3 -> HeroesEvolvedConfig.COMMON
                    .timeStopLevelThreeEnergyCost.get();
            case 4 -> HeroesEvolvedConfig.COMMON
                    .timeStopLevelFourEnergyCost.get();
            case 5 -> HeroesEvolvedConfig.COMMON
                    .timeStopLevelFiveEnergyCost.get();
            default -> throw new IllegalStateException(
                    "Unexpected Time Stop power level."
            );
        };
    }

    public static int cooldownTicksForLevel(int powerLevel) {
        return switch (Math.clamp(powerLevel, 3, 5)) {
            case 3 -> HeroesEvolvedConfig.COMMON
                    .timeStopLevelThreeCooldownTicks.get();
            case 4 -> HeroesEvolvedConfig.COMMON
                    .timeStopLevelFourCooldownTicks.get();
            case 5 -> HeroesEvolvedConfig.COMMON
                    .timeStopLevelFiveCooldownTicks.get();
            default -> throw new IllegalStateException(
                    "Unexpected Time Stop power level."
            );
        };
    }

    private static int durationSecondsForLevel(int powerLevel) {
        return switch (Math.clamp(powerLevel, 3, 5)) {
            case 3 -> Math.min(HeroesEvolvedConfig.COMMON
                    .timeStopLevelThreeDurationSeconds.get(), 6);
            case 4 -> Math.min(HeroesEvolvedConfig.COMMON
                    .timeStopLevelFourDurationSeconds.get(), 8);
            case 5 -> Math.min(HeroesEvolvedConfig.COMMON
                    .timeStopLevelFiveDurationSeconds.get(), 10);
            default -> throw new IllegalStateException(
                    "Unexpected Time Stop power level."
            );
        };
    }

    static boolean stopsProjectile(Projectile shot, Vec3 end) {
        return getContainingField(shot, (ServerLevel) shot.level(), end) != null;
    }

    static boolean controlsShot(ServerPlayer player, Projectile shot, Vec3 end) {
        TimeStopField field = ACTIVE_FIELDS.get(player.getUUID());
        return field != null && !field.hasEnded() && field.crosses(shot.level(), shot.position(), end);
    }

    private static TimeStopField getContainingField(
            Entity entity,
            ServerLevel level
    ) {
        return getContainingField(entity, level, entity.position());
    }

    private static TimeStopField getContainingField(Entity entity, ServerLevel level, Vec3 end) {
        for (TimeStopField field : ACTIVE_FIELDS.values()) {
            if (!field.ownerId().equals(entity.getUUID())
                    && !entity.getUUID().equals(field.companion)
                    && !TemporalSharing.movesWith(field.ownerId, entity)
                    && !TemporalMobTime.perceives(entity)
                    // Whatever the traveller (or their companion) carries moves with them.
                    && !field.ownerId().equals(entity.getRootVehicle().getUUID())
                    && !entity.getRootVehicle().getUUID().equals(field.companion)
                    && !entity.isSpectator()
                    && !com.jayptucker.heroesevolved.speed.SpeedService.outrunsTime(entity)
                    && !field.hasEnded() && !field.paused
                    && !(field.cracked && TimeGeometry.lapsing(field.age))
                    && field.crosses(level, entity.position(), end)
                    // Asked last, as it begins the moment it has them: Sylar steps into it a second after it reaches him.
                    && !OwnClock.loose(entity, field, field.ownerId())) {
                return field;
            }
        }

        return null;
    }

    /** Plays the same cue for freezing time and returning it to normal. */
    private static void playTemporalCue(
            ServerLevel level,
            Vec3 position,
            ServerPlayer owner
    ) {
        owner.playNotifySound(
                ModSounds.TIME_SLOW_STOP.get(),
                SoundSource.PLAYERS,
                0.90F,
                1.0F
        );
        // Everyone in reach hears time stop and start again, even those it holds.
        TimeVeil.aloud(() -> level.playSound(
                owner,
                position.x,
                position.y,
                position.z,
                ModSounds.TIME_SLOW_STOP.get(),
                SoundSource.PLAYERS,
                0.90F,
                1.0F
        ));
    }

    private static final class TimeStopField {
        private final UUID ownerId;
        private final ResourceKey<Level> dimension;
        /** Where it began; it stays there until it ends (an Hour goes with its owner). */
        private Vec3 center;
        private int remainingTicks;
        private final UUID companion;

        /** Its own reach (Held Breath, an Hour), whatever the server's is; 0 for the server's. */
        private double reach;
        /** The Thirteenth Hour's, and whether its owner is standing still. */
        private boolean hour, paused;
        /** Ticks the last second off the dial still pays for, and the tier its drain is priced at. */
        private int free, tier;

        private double radius() { return reach > 0 ? reach : TimeFlow.radius(); }

        private boolean reaches(Level level, Vec3 at) {
            if (paused) return false;
            return reach > 0 ? level.dimension().equals(dimension) && TimeFlow.within(center, reach, at.x, at.z)
                    : TimeFlow.reaches(dimension, center, TimeFlow.radius(), level, at);
        }

        private boolean crosses(Level level, Vec3 start, Vec3 end) {
            if (paused) return false;
            return reach > 0 ? reaches(level, start) || reaches(level, end) : TimeFlow.crosses(dimension, center, TimeFlow.radius(), level, start, end);
        }
        /** Started from the key: lasts while stamina is paid. */
        private final boolean held;
        /** Started in cracked time (TimeCrack): it stutters. How long it has run. */
        private boolean cracked;
        private int age;

        private TimeStopField(
                UUID ownerId,
                ResourceKey<Level> dimension,
                Vec3 center,
                int remainingTicks, UUID companion, boolean held
        ) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.center = center;
            this.remainingTicks = remainingTicks;
            this.companion = companion;
            this.held = held;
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
            age++;
            return hasEnded();
        }

        private boolean hasEnded() {
            return remainingTicks <= 0;
        }
    }

    private static final class StoredImpact {
        private final net.minecraft.world.entity.LivingEntity target;
        private final UUID ownerId;
        private float damage;
        private int hits;
        /** Compound Interest, read when the blow was stored (the holder may be gone when they land). */
        private boolean compound;
        private Vec3 push = Vec3.ZERO;

        private StoredImpact(
                net.minecraft.world.entity.LivingEntity target,
                UUID ownerId
        ) {
            this.target = target;
            this.ownerId = ownerId;
        }
    }
}
