package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rewind: undo the last fifteen seconds of your own timeline. You snap back to
 * where you stood, nearby changed blocks are restored, lost health returns,
 * and flames that caught you since are put out.
 *
 * <p>It can undo your own death. Your history survives dying, and for fifteen seconds after a
 * death you can rewind past it: from the death screen, or with the Rewind key once you've
 * respawned. You come back where you stood fifteen seconds before you pressed it, with the
 * inventory and experience you had then, and what you dropped when you died is gone again.</p>
 */
public final class TimeRewindService {
    private static final int SAMPLE_INTERVAL_TICKS = 5;
    /** A tap goes back this far; a held key dials anywhere from {@link #SHORTEST_SECONDS} to {@link #LONGEST_SECONDS}. */
    public static final int REWIND_SECONDS = 15, SHORTEST_SECONDS = 5, LONGEST_SECONDS = 30;
    /** A death stays rewindable this long; the history reaches back the dial's longest. */
    private static final int REWIND_TICKS = 20 * REWIND_SECONDS, KEEP_TICKS = 20 * LONGEST_SECONDS;
    private static final Map<UUID, Deque<Sample>> HISTORY = new HashMap<>();
    /** A recent death that can still be rewound: when, where, and whether the death screen asked for it. */
    private static final class Death {
        final long time; final ResourceKey<Level> dimension; boolean requested;
        Death(long time, ResourceKey<Level> dimension) { this.time = time; this.dimension = dimension; }
    }
    private static final Map<UUID, Death> DEATHS = new HashMap<>();
    private static final java.util.Set<UUID> PENDING_DEATH_REWINDS = new java.util.HashSet<>();
    public static final ResourceLocation REWIND_ID = ResourceLocation.fromNamespaceAndPath("heroesevolved", "time_rewind");
    /** True while a death rewind carries the player across dimensions; the dimension change must not erase their history. */
    private static boolean crossingForRewind;

    private TimeRewindService() {
    }

    /** Records recent states for every awakened Time Manipulation user. */
    public static void tick(MinecraftServer server) {
        long gameTime = server.overworld().getGameTime();
        RewindTravel.tick(server);
        TimeRewindDial.tick(server, gameTime);
        TimeRewindPlayers.tick(server, gameTime);
        // The death screen's Rewind runs on the tick after the respawn it asked for.
        for (UUID id : List.copyOf(PENDING_DEATH_REWINDS)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            PENDING_DEATH_REWINDS.remove(id);
            if (player != null && player.isAlive() && rewind(player)) payForDeathRewind(player);
        }
        DEATHS.values().removeIf(death -> gameTime - death.time > REWIND_TICKS);
        if (gameTime % SAMPLE_INTERVAL_TICKS != 0) {
            return;
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            record(player, gameTime);
            showMarker(player);
        }
        TimeRewindBlocks.prune(gameTime);
        TimeRewindEntities.prune(gameTime);
    }

    static void record(ServerPlayer player, long gameTime) {
        // An empath carrying Space-Time keeps a history too, so a borrowed Rewind has something to fold back
        // (December 2026: only owners recorded, and an Echo of Rewind was always refused).
        if (!hasAwakenedTimeManipulation(player)
                && !com.jayptucker.heroesevolved.mimicry.MimicryService.carries(player, ModAbilities.TIME_MANIPULATION_ID)) {
            // Only drop what Rewind kept: the shared journals may be a speedster's (see SpeedOverrun).
            if (HISTORY.containsKey(player.getUUID()) || DEATHS.containsKey(player.getUUID())) forget(player);
            return;
        }
        // A dead body records nothing, but its history is kept: the death can still be rewound.
        if (!player.isAlive()) return;
        Deque<Sample> samples = HISTORY.computeIfAbsent(player.getUUID(), ignored -> new ArrayDeque<>());
        long blockRevision = TimeRewindBlocks.track(player);
        TimeRewindBlocks.anchor(player, gameTime);
        samples.addLast(new Sample(gameTime, player.level().dimension(), player.position(),
                player.getYRot(), player.getXRot(), player.getHealth(), player.isOnFire(), blockRevision,
                TimeRewindEntities.capture(player), TimeRewindContainers.capture(player)));
        while (!samples.isEmpty() && samples.getFirst().gameTime < gameTime - KEEP_TICKS - 20) {
            samples.removeFirst();
        }
    }

    /** Can Rewind go back the tap's fifteen seconds right now? */
    public static boolean canRewind(ServerPlayer player) { return canRewind(player, REWIND_SECONDS); }

    /** Can Rewind go back {@code seconds} right now: is there a complete recording that far back? */
    public static boolean canRewind(ServerPlayer player, int seconds) {
        Sample target = target(player, seconds);
        return target != null && target.entities.complete() && target.containers.complete()
                && TimeRewindBlocks.plan(player, target.blockRevision, target.dimension) != null;
    }

    /**
     * How many whole seconds back the history reaches now, up to {@link #LONGEST_SECONDS} (0 when there is none). The
     * dial never winds past it; the rewind itself still checks the recording is complete.
     */
    public static int reach(ServerPlayer player) {
        Deque<Sample> samples = HISTORY.get(player.getUUID());
        if (samples == null || samples.isEmpty()) return 0;
        long now = player.getServer().overworld().getGameTime();
        if (DEATHS.get(player.getUUID()) == null && samples.getLast().gameTime < now - SAMPLE_INTERVAL_TICKS) return 0;
        return (int) Math.clamp((now - samples.getFirst().gameTime) / 20, 0, LONGEST_SECONDS);
    }

    /** Puts the private marker where a rewind of {@code seconds} would land. False if there is no such moment. */
    static boolean mark(ServerPlayer player, int seconds) {
        Sample target = target(player, seconds);
        if (target == null) return false;
        Spot spot = spot(player, target, seconds * 20);
        com.jayptucker.heroesevolved.network.TimeGhostPayload.marker(player, spot.at, spot.yaw, seconds * 20);
        return true;
    }

    /** Where a rewind lands: a spot, and which way you face there. */
    record Spot(Vec3 at, float yaw, float pitch) {}

    /**
     * Where a rewind of {@code ticks} lands: exactly where you were that many ticks ago (Trello #231), not at the last
     * whole sample before it, which is up to {@link #SAMPLE_INTERVAL_TICKS} earlier and made the ghost of where you
     * would land hop four times a second. The world itself still goes back to {@code target}'s sample, at most a few
     * ticks before. The sample's own spot when the path has nothing there (across a death, a portal, a gap).
     */
    static Spot spot(ServerPlayer player, Sample target, int ticks) {
        long moment = player.getServer().overworld().getGameTime() - ticks;
        if (moment >= target.gameTime && moment - target.gameTime < SAMPLE_INTERVAL_TICKS) {
            TimeRewindPlayers.Point exact = TimeRewindPlayers.pointAt(player.getUUID(), moment);
            if (exact != null && exact.dimension().equals(target.dimension) && exact.at().distanceToSqr(target.position) < 16)
                return new Spot(exact.at(), exact.yaw(), exact.pitch());
        }
        return new Spot(target.position, target.yaw, target.pitch);
    }

    // ------------------------------------------------------------------
    // Rewinding a death
    // ------------------------------------------------------------------

    /**
     * The ghost only you can see: where Rewind would put you if you pressed it now. Shown while Rewind
     * is unlocked and ready and the spot is more than a couple of blocks away.
     */
    private static void showMarker(ServerPlayer player) {
        if (!player.isAlive() || com.jayptucker.heroesevolved.mimicry.MimicryService.unlockTier(player, com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID) < Rewrites.OPENS
                || com.jayptucker.heroesevolved.cooldown.CooldownService.isOnCooldown(player, REWIND_ID)
                || TimeRewindDial.dialing(player)) return;
        // (Not in Sylar's death: it stood where they ran him through, see-through, beside him in Peter's and Claire's shots.)
        if (com.jayptucker.heroesevolved.endgame.LastCut.watching(player)) return;
        Sample target = findTarget(HISTORY.get(player.getUUID()), player.getServer().overworld().getGameTime(), player.level().dimension(), false, REWIND_TICKS);
        if (target == null) return;
        Spot spot = spot(player, target, REWIND_TICKS);
        if (spot.at.distanceToSqr(player.position()) < 4) return;
        com.jayptucker.heroesevolved.network.TimeGhostPayload.marker(player, spot.at, spot.yaw, REWIND_TICKS);
    }

    /** Before skill-tree and balance adjustments: four minutes until tier 5 (Power Level 15), two and a half from it. */
    public static int cooldownTicks(int level) {
        var config = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;
        return 20 * (level >= 5 ? config.timeRewindCooldownLevel5Seconds.get() : config.timeRewindCooldownLevel4Seconds.get());
    }

    /**
     * The death screen's rewind costs what the key does, the full stamina cost and the full cooldown.
     * A body just back from the dead rarely has the stamina, so it overexerts rather than failing.
     */
    private static void payForDeathRewind(ServerPlayer player) {
        int level = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(player);
        int cost = com.jayptucker.heroesevolved.skills.SkillTreeService.activationCost(player, ModAbilities.TIME_MANIPULATION_ID,
                com.jayptucker.heroesevolved.ability.PowerBalance.energy(REWIND_ID,
                        com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.timeRewindEnergyCost.get()));
        int spent = com.jayptucker.heroesevolved.energy.PlayerEnergyService.getEnergy(player) >= cost
                ? com.jayptucker.heroesevolved.energy.PlayerEnergyService.consumeUpTo(player, cost)
                : com.jayptucker.heroesevolved.energy.OverexertionService.apply(player, cost);
        MasteryService.awardEnergySpent(player, spent);
        int cooldown = com.jayptucker.heroesevolved.skills.SkillTreeService.cooldown(player, ModAbilities.TIME_MANIPULATION_ID,
                com.jayptucker.heroesevolved.ability.PowerBalance.cooldown(REWIND_ID, cooldownTicks(level)));
        com.jayptucker.heroesevolved.cooldown.CooldownService.startCooldown(player, REWIND_ID, cooldown);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(player);
    }

    /** A player died. If they could rewind right now, the death stays rewindable for fifteen seconds. */
    public static void died(ServerPlayer player) {
        if (!hasAwakenedTimeManipulation(player) || HISTORY.get(player.getUUID()) == null
                || com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(player) < Rewrites.OPENS
                || com.jayptucker.heroesevolved.cooldown.CooldownService.isOnCooldown(player, REWIND_ID)
                || com.jayptucker.heroesevolved.time.intro.TimeIntroService.isVisiting(player)
                || com.jayptucker.heroesevolved.time.intro.TimeIntroService.isCity(player.level())
                // A scene's world can't be rewound back into, except a fight that still runs there (FixedInTime).
                || !FixedInTime.undoable(player.serverLevel())) return;
        long now = player.getServer().overworld().getGameTime();
        DEATHS.put(player.getUUID(), new Death(now, player.level().dimension()));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.jayptucker.heroesevolved.network.DeathRewindPayload(REWIND_TICKS));
    }

    /** The death screen's Rewind button: rewind as soon as the player has respawned. */
    public static void requestDeathRewind(ServerPlayer player) {
        Death death = DEATHS.get(player.getUUID());
        if (death != null) death.requested = true;
    }

    /** A new life. Keep the old history while its death can still be rewound; otherwise start fresh. */
    public static void respawned(ServerPlayer player) {
        Death death = DEATHS.get(player.getUUID());
        // Only a time user's own history ends with an unrewindable death; the shared journals may be a speedster's.
        if (death == null) { if (HISTORY.containsKey(player.getUUID())) forget(player); return; }
        if (death.requested) PENDING_DEATH_REWINDS.add(player.getUUID());
    }

    public static boolean canRewindDeath(ServerPlayer player) {
        return DEATHS.containsKey(player.getUUID());
    }

    /** Could this player's death still be undone: offered and not yet expired, or asked for and waiting to run? */
    public static boolean deathPending(UUID id) {
        return DEATHS.containsKey(id) || PENDING_DEATH_REWINDS.contains(id);
    }

    /** Is this rewind target from before a death that can still be undone? */
    private static boolean acrossDeath(ServerPlayer player, Sample target) {
        Death death = DEATHS.get(player.getUUID());
        return death != null && target.gameTime <= death.time;
    }

    /** The tap's rewind (and the death screen's): fifteen seconds. */
    public static boolean rewind(ServerPlayer player) { return rewind(player, REWIND_SECONDS); }

    /** How long the trip back takes for a rewind of {@code seconds}: the tap's 1.5 seconds, a little more or less. */
    static int travelTicks(int seconds) { return Math.max(20, RewindTravel.MOMENT_TICKS + seconds - REWIND_SECONDS); }

    /** Rewinds {@code seconds} (the dial's choice, {@link #SHORTEST_SECONDS} to {@link #LONGEST_SECONDS}). */
    public static boolean rewind(ServerPlayer player, int seconds) {
        seconds = Math.clamp(seconds, SHORTEST_SECONDS, LONGEST_SECONDS);
        Sample target = target(player, seconds);
        if (target == null) {
            player.displayClientMessage(Component.literal("Record " + seconds + " seconds before rewinding."), true);
            return false;
        }
        boolean undoingDeath = acrossDeath(player, target);
        // Bosses and their fights are fixed in time: no reaching back across a fight's end, or into or out of a scene.
        Component settled = FixedInTime.refusal(player, target.gameTime, target.dimension, target.position, undoingDeath);
        if (settled != null) {
            player.displayClientMessage(settled.copy().withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        // History crosses worlds: fifteen seconds ago may have been somewhere else.
        ServerLevel home = player.getServer().getLevel(target.dimension);
        if (home == null || !target.entities.complete() || !target.containers.complete()) {
            player.displayClientMessage(Component.literal("There were too many entities to record a complete rewind. Wait for a complete history."), true);
            return false;
        }
        TimeRewindBlocks.Plan blocks = TimeRewindBlocks.plan(player, target.blockRevision, target.dimension);
        if (blocks == null) {
            player.displayClientMessage(Component.literal(
                    "The recent timeline is still being recorded. Wait " + seconds + " seconds."), true);
            return false;
        }
        Spot spot = spot(player, target, seconds * 20);
        AABB destinationBox = player.getBoundingBox().move(spot.at.subtract(player.position()));
        if (!TimeRewindBlocks.canOccupy(player, destinationBox, blocks)) {
            player.displayClientMessage(Component.literal(
                    "Your position from " + seconds + " seconds ago is now obstructed."), true);
            return false;
        }
        Deque<Sample> samples = HISTORY.get(player.getUUID());
        String back = "Time folds back " + seconds + " seconds.";

        // Foreknowledge: you remember who hurt you in the seconds you are about to undo.
        SpaceTimeSkills.remember(player, seconds * 20);
        TimeStopService.stop(player);
        TimeSlowService.stop(player);
        SpaceTimeService.forget(player);
        // The world snaps back at once; everyone it reaches is carried back through their own past (RewindTravel)
        // and lands in it as they were. The one rewinding lands exactly where they stood.
        UUID caster = player.getUUID();
        Sample landingAt = target;
        TimeRewindEntities.Landing landing = RewindTravel.landing(target.gameTime, travelTicks(seconds), current -> {
            if (!current.getUUID().equals(caster)) return;
            ServerLevel level = current.getServer().getLevel(landingAt.dimension);
            if (level != null) current.teleportTo(level, spot.at.x, spot.at.y, spot.at.z, spot.yaw, spot.pitch);
            current.resetFallDistance();
            if (landingAt.health > current.getHealth()) current.setHealth(Math.min(current.getMaxHealth(), landingAt.health));
            if (!landingAt.onFire) current.clearFire();
            // Coming back from the dead: a hardcore respawn would otherwise leave them spectating.
            if (undoingDeath && current.getServer().isHardcore() && current.isSpectator()) current.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            current.displayClientMessage(Component.literal(undoingDeath
                    ? back + " Your death never happened." : back).withStyle(ChatFormatting.GOLD), true);
        });
        TimeRewindBlocks.restore(player, blocks);
        TimeRewindContainers.restore(player, home, target.containers);
        // Except You: whoever they looked at as they pressed stays exactly as they are now.
        UUID except = Rewrites.except(player);
        java.util.Set<UUID> restored = TimeRewindEntities.restore(player, home, target.entities, target.gameTime, landing, except);
        // Anyone else who died in reach since then lives again (the rewind's own frame may not have held them).
        TimeRewindPlayers.undoDeaths(player, target.gameTime, target.dimension, target.position, restored, landing);
        if (undoingDeath) {
            DEATHS.remove(player.getUUID());
            com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(player, ModAbilities.TIME_MANIPULATION_ID);
        }

        // The rewound seconds no longer happened; you cannot rewind into them.
        if (samples != null) samples.clear();
        TimeRewindBlocks.forget(player.getUUID());
        TimeRewindEntities.forget(player.getUUID());
        TimeRewindContainers.forget(player.getUUID());
        MasteryService.markPowerUse(player, ModAbilities.TIME_MANIPULATION_ID);
        TemporalStoryService.reach(player, TemporalStoryService.REWRITE);
        Rewrites.rewound(player, seconds * 20);
        return true;
    }

    public static void forget(ServerPlayer player) {
        if (crossingForRewind) return;
        TimeRewindDial.cancel(player);
        DEATHS.remove(player.getUUID());
        PENDING_DEATH_REWINDS.remove(player.getUUID());
        HISTORY.remove(player.getUUID());
        TimeRewindBlocks.forget(player.getUUID());
        TimeRewindEntities.forget(player.getUUID());
        TimeRewindContainers.forget(player.getUUID());
    }

    public static void clear() {
        TimeRewindDial.clear();
        RewindTravel.clear();
        TimeRewindPlayers.clear();
        HISTORY.clear();
        DEATHS.clear();
        PENDING_DEATH_REWINDS.clear();
        TimeRewindBlocks.clear();
        TimeRewindEntities.clear();
        TimeRewindContainers.clear();
        FixedInTime.clear();
    }

    /** Use the same clock for recording and selecting history, in every dimension. */
    private static Sample target(ServerPlayer player, int seconds) {
        long now = player.serverLevel().getServer().overworld().getGameTime();
        Deque<Sample> samples = HISTORY.get(player.getUUID());
        Death death = DEATHS.get(player.getUUID());
        if (death != null) {
            // After a death the history may have stopped (still dead) or moved on (respawned elsewhere):
            // the target is still that many seconds ago, in whatever world that was.
            Sample before = findTarget(samples, now, null, true, seconds * 20);
            if (before != null && before.gameTime <= death.time) return before;
        }
        // That moment may have been in another world: the rewind takes you back across.
        return findTarget(samples, now, null, false, seconds * 20);
    }

    /** The last recorded state at or before the cutoff {@code ticks} ago. */
    private static Sample findTarget(Deque<Sample> samples, long gameTime, ResourceKey<Level> dimension, boolean allowStale, int ticks) {
        if (samples == null || samples.isEmpty()
                || !allowStale && samples.getLast().gameTime < gameTime - SAMPLE_INTERVAL_TICKS) {
            return null;
        }

        long cutoff = gameTime - ticks;
        var newestFirst = samples.descendingIterator();
        while (newestFirst.hasNext()) {
            Sample sample = newestFirst.next();
            if (sample.gameTime <= cutoff) {
                // Never substitute a shorter rewind when history is incomplete,
                // or reuse a stale state from another dimension or session.
                return sample.gameTime >= cutoff - SAMPLE_INTERVAL_TICKS
                        && (dimension == null || sample.dimension.equals(dimension)) ? sample : null;
            }
        }
        return null;
    }

    private static boolean hasAwakenedTimeManipulation(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey()
                        .equals(ModAbilities.TIME_MANIPULATION_ID)
                        && entry.getValue().isUnlocked())
                .isPresent();
    }

    private record Sample(
            long gameTime,
            ResourceKey<Level> dimension,
            Vec3 position,
            float yaw,
            float pitch,
            float health,
            boolean onFire,
            long blockRevision,
            TimeRewindEntities.Frame entities,
            TimeRewindContainers.Frame containers
    ) {
    }
}
