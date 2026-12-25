package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Physical entity/inventory history. Power ownership, Mastery and cooldowns are never rolled back. */
public final class TimeRewindEntities {
    public static final int MAX_ENTITIES = 2048;
    private record State(UUID id, CompoundTag tag, Vec3 position, UUID vehicle) {}
    public record Frame(Map<UUID, State> states, Vec3 center, boolean complete) {}
    private static final Map<UUID, Map<UUID, Long>> BIRTHS = new HashMap<>();
    private static final Map<UUID, Frame> PREVIOUS = new HashMap<>();
    /**
     * Entities a rewind un-made that were sitting in unloaded chunks at the time (a death's drops, after
     * respawning far away). They are refused if their chunk loads them back, so nothing is duplicated.
     */
    private static final Map<UUID, Long> UNMADE = new HashMap<>();
    private static boolean restoring;
    private TimeRewindEntities() {}

    public static Frame capture(ServerPlayer caster) {
        double radius = TimeRewindBlocks.RECORDING_RADIUS + 24;
        var entities = new ArrayList<>(caster.serverLevel().getEntities((Entity) null, new AABB(caster.position(), caster.position()).inflate(radius),
                entity -> entity.isAlive() && !entity.isSpectator() && !FixedInTime.entity(entity)));
        // The caster might not be in entity lookup during login or a controlled server test.
        if (!entities.contains(caster)) entities.add(caster);
        if (entities.size() > MAX_ENTITIES) return new Frame(Map.of(), caster.position(), false);
        Map<UUID, State> states = new HashMap<>();
        Frame previous = PREVIOUS.get(caster.getUUID());
        for (Entity entity : entities) {
            CompoundTag tag = tag(entity);
            State last = previous == null ? null : previous.states.get(entity.getUUID());
            // Stationary entities share immutable NBT between frames. One that moved cannot match, so the deep compare
            // (as costly as the save) is skipped for it (December 2026 performance audit).
            if (last != null && last.position.equals(entity.position()) && last.tag.equals(tag)) tag = last.tag;
            states.put(entity.getUUID(), new State(entity.getUUID(), tag, entity.position(),
                    entity.getVehicle() == null ? null : entity.getVehicle().getUUID()));
        }
        Frame frame = new Frame(Map.copyOf(states), caster.position(), true);
        PREVIOUS.put(caster.getUUID(), frame);
        BIRTHS.computeIfAbsent(caster.getUUID(), ignored -> new HashMap<>());
        return frame;
    }
    public static void born(Entity entity, boolean loadedFromDisk) {
        if (restoring || loadedFromDisk || entity instanceof ServerPlayer || !(entity.level() instanceof ServerLevel level)) return;
        long now = level.getServer().overworld().getGameTime();
        TimeRewindPlayers.born(entity, now);
        // A boss, its fight's creatures and a scene's people are never un-made (FixedInTime).
        if (FixedInTime.entity(entity)) return;
        double radius = TimeRewindBlocks.RECORDING_RADIUS;
        for (var entry : BIRTHS.entrySet()) {
            // Near the time user now, or near anywhere they have been recently.
            Entity caster = level.getPlayerByUUID(entry.getKey());
            if (caster != null && entity.distanceToSqr(caster) <= radius * radius
                    || TimeRewindBlocks.covers(entry.getKey(), level.dimension(), entity.position()))
                entry.getValue().put(entity.getUUID(), now);
        }
    }

    /** Where a player's tag keeps what they wore in other mods' slots ({@code compat/worn/WornGear.snapshot}). */
    public static final String WORN = "HeroesWorn";
    /** Where a player's tag keeps the lives they had spent in each great fight then ({@code combat/BossLives}). */
    static final String LIVES_WITHER = "HeroesLivesWither", LIVES_FINALE = "HeroesLivesFinale";

    /** What a rewind keeps of an entity: everything but its passengers (plus a player's radiation stress and worn gear). */
    static CompoundTag tag(Entity entity) {
        CompoundTag tag = entity.saveWithoutId(new CompoundTag());
        tag.putString("id", EntityType.getKey(entity.getType()).toString());
        tag.remove("Passengers");
        if (entity instanceof ServerPlayer player) {
            tag.putInt("HeroesRadiationStress", player.getData(ModDataAttachments.PLAYER_RADIATION_STRESS));
            // Lives spent in the great fights: a death the rewind undoes gives back the life it cost (combat/BossLives).
            var lives = com.jayptucker.heroesevolved.combat.BossLives.lost(player);
            tag.putInt(LIVES_WITHER, lives.wither());
            tag.putInt(LIVES_FINALE, lives.finale());
            // What they wear in other mods' slots (Curios, Accessories, a Traveler's Backpack): the player's own save keeps
            // it in those mods' attachments, which restorePlayer never reads, so the rewind keeps its own copy.
            ListTag worn = com.jayptucker.heroesevolved.compat.worn.WornGear.snapshot(player, player.registryAccess());
            if (worn != null) tag.put(WORN, worn);
        }
        return tag;
    }

    /** Takes back something a rewind un-made: gone now, or refused when its chunk loads it again. */
    static void unmake(ServerLevel level, UUID id) {
        Entity entity = find(level, id);
        if (entity != null && FixedInTime.entity(entity)) return;
        if (entity != null && !(entity instanceof ServerPlayer)) entity.discard();
        else if (entity == null) UNMADE.put(id, level.getServer().overworld().getGameTime());
    }
    static Entity find(ServerLevel level, UUID id) {
        for (ServerLevel world : level.getServer().getAllLevels()) {
            Entity entity = world.getEntity(id); if (entity != null) return entity;
        }
        return level.getServer().getPlayerList().getPlayer(id);
    }
    /** How a player the rewind reaches is put back: at once, or after travelling back through their own past. */
    @FunctionalInterface
    public interface Landing { void land(ServerPlayer player, ServerLevel level, CompoundTag state); }

    /** Puts players straight back. */
    public static final Landing AT_ONCE = TimeRewindEntities::restorePlayer;

    public static java.util.Set<UUID> restore(ServerPlayer caster, Frame frame, long cutoff) {
        return restore(caster, caster.serverLevel(), frame, cutoff, AT_ONCE);
    }

    /**
     * Puts back what the frame recorded in {@code level} (the world it was taken in), players through
     * {@code landing}; returns the ids of the entities (and players) it put back.
     */
    public static java.util.Set<UUID> restore(ServerPlayer caster, ServerLevel level, Frame frame, long cutoff, Landing landing) {
        return restore(caster, level, frame, cutoff, landing, null);
    }
    /** The same, leaving {@code except} (or nobody, if null) as they are now; they count as put back. */
    static java.util.Set<UUID> restore(ServerPlayer caster, ServerLevel level, Frame frame, long cutoff, Landing landing, UUID except) {
        if (!frame.complete) throw new IllegalStateException("Entity history is incomplete");
        double radius = TimeRewindBlocks.RECORDING_RADIUS, radiusSqr = radius * radius;
        restoring = true;
        try {
            for (var birth : BIRTHS.getOrDefault(caster.getUUID(), Map.of()).entrySet()) {
                if (birth.getValue() > cutoff && !frame.states.containsKey(birth.getKey()) && !birth.getKey().equals(except)) unmake(level, birth.getKey());
            }
            Map<UUID, Entity> restored = new HashMap<>();
            UUID kept = null;
            for (State state : frame.states.values()) {
                Entity current = state.id.equals(caster.getUUID()) ? caster : find(level, state.id);
                if (current != null && current != caster && state.id.equals(except)) { kept = current.getUUID(); continue; }
                // Recorded before it became part of a fight (a shot a boss reflected, a mob a scene took up): left as it is now.
                if (current != null && FixedInTime.entity(current)) continue;
                boolean inside = state.position.distanceToSqr(frame.center) <= radiusSqr
                        || current != null && current.level() == caster.level() && current.position().distanceToSqr(caster.position()) <= radiusSqr;
                if (!inside) continue;
                if (current instanceof ServerPlayer player) {
                    if (!player.isAlive()) player = level.getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                    landing.land(player, level, state.tag);
                    restored.put(state.id, player); continue;
                }
                // Offline players cannot be recreated as NPCs or have their account duplicated.
                if (state.tag.getString("id").equals("minecraft:player")) {
                    PendingPlayerRewinds.get(level.getServer()).put(state.id, level.dimension().location(), state.tag);
                    continue;
                }
                if (current != null && (current.level() != level || current instanceof LivingEntity && !current.isAlive())) {
                    current.discard(); current = null;
                }
                if (current == null || current.isRemoved()) {
                    Entity entity = EntityType.loadEntityRecursive(state.tag.copy(), level, value -> value);
                    if (entity != null && level.addFreshEntity(entity)) current = entity;
                } else {
                    com.jayptucker.heroesevolved.cryo.CryoService.releaseEntity(current);
                    current.stopRiding(); current.load(state.tag.copy());
                }
                if (current != null) {
                    current.teleportTo(state.position.x, state.position.y, state.position.z);
                    current.hurtMarked = true; restored.put(state.id, current);
                }
            }
            for (State state : frame.states.values()) {
                Entity rider = restored.get(state.id), vehicle = state.vehicle == null ? null : restored.get(state.vehicle);
                if (rider != null && vehicle != null) rider.startRiding(vehicle, true);
            }
            java.util.Set<UUID> all = new java.util.HashSet<>(restored.keySet());
            if (kept != null) all.add(kept);
            return java.util.Set.copyOf(all);
        } finally { restoring = false; }
    }
    public static void restorePlayer(ServerPlayer player, ServerLevel level, CompoundTag tag) {
        com.jayptucker.heroesevolved.cryo.CryoService.releaseEntity(player);
        player.stopRiding();
        var pos = tag.getList("Pos", 6); var rotation = tag.getList("Rotation", 5); var motion = tag.getList("Motion", 6);
        player.teleportTo(level, pos.getDouble(0), pos.getDouble(1), pos.getDouble(2), rotation.getFloat(0), rotation.getFloat(1));
        player.setHealth(Math.clamp(tag.getFloat("Health"), 1, player.getMaxHealth()));
        player.setAbsorptionAmount(Math.max(0, tag.getFloat("AbsorptionAmount")));
        player.getInventory().load(tag.getList("Inventory", 10));
        // Baubles back in the slots they were in then; anything with no slot left goes to the inventory, or at their feet.
        if (tag.contains(WORN, net.minecraft.nbt.Tag.TAG_LIST))
            for (var loose : com.jayptucker.heroesevolved.compat.worn.WornGear.restore(player, tag.getList(WORN, net.minecraft.nbt.Tag.TAG_COMPOUND), player.registryAccess()))
                if (!player.getInventory().add(loose)) player.drop(loose, false);
        player.getFoodData().readAdditionalSaveData(tag);
        player.experienceLevel = tag.getInt("XpLevel"); player.totalExperience = tag.getInt("XpTotal"); player.experienceProgress = tag.getFloat("XpP");
        player.removeAllEffects();
        ListTag effects = tag.getList("active_effects", 10);
        for (int i = 0; i < effects.size(); i++) {
            var effect = net.minecraft.world.effect.MobEffectInstance.load(effects.getCompound(i));
            if (effect != null) player.addEffect(effect);
        }
        player.setRemainingFireTicks(tag.getShort("Fire")); player.resetFallDistance();
        player.setDeltaMovement(new Vec3(motion.getDouble(0), motion.getDouble(1), motion.getDouble(2)));
        player.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, Math.clamp(tag.getInt("HeroesRadiationStress"), 0, 100));
        if (tag.contains(LIVES_WITHER) && tag.contains(LIVES_FINALE))
            com.jayptucker.heroesevolved.combat.BossLives.rewound(player, tag.getInt(LIVES_WITHER), tag.getInt(LIVES_FINALE));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
        player.inventoryMenu.broadcastFullState();
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetExperiencePacket(player.experienceProgress, player.totalExperience, player.experienceLevel));
        // Back in a fight they left by dying: it takes them back as the body they have now (a respawn is a new player object).
        FixedInTime.landed(player);
    }
    public static void prune(long now) {
        // Long enough for the longest rewind (a speedster's minute); shorter ones ignore births before their cutoff.
        for (var births : BIRTHS.values()) births.values().removeIf(time -> now - time > TimeRewindBlocks.LONGEST_RETENTION_TICKS + 40);
        UNMADE.values().removeIf(time -> now - time > 20 * 60 * 10);
    }

    /** True (once) if this entity was un-made by a rewind while its chunk was unloaded: it must not come back. */
    public static boolean unmade(Entity entity) {
        return UNMADE.remove(entity.getUUID()) != null;
    }
    public static void forget(UUID id) { BIRTHS.remove(id); PREVIOUS.remove(id); }
    /** For tests and debugging: when this entity was recorded as appearing near this caster, or -1. */
    public static long birth(UUID caster, UUID entity) { return BIRTHS.getOrDefault(caster, Map.of()).getOrDefault(entity, -1L); }
    public static void clear() { BIRTHS.clear(); PREVIOUS.clear(); UNMADE.clear(); restoring = false; }
}
