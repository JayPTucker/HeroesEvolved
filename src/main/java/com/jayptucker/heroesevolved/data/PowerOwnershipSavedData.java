package com.jayptucker.heroesevolved.data;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * One persistent owner per power, shared by every dimension and retained while owners are offline. The Formula can also
 * wake a power someone else holds, and an admin can let more than one player have the same: those holders are {@link #shared}
 * beside the owner, never in its place, and lose the share when the power leaves them. When the owner lets it go, whoever
 * has shared it longest owns it ({@link #release}): a power somebody still has is never free for a third.
 */
public final class PowerOwnershipSavedData extends SavedData {
    public static final String NAME = "heroesevolved_power_owners";
    private final Map<ResourceLocation, UUID> owners = new HashMap<>();
    private final Map<ResourceLocation, Set<UUID>> shared = new HashMap<>();
    /** What still sits in the saved file of someone who isn't here, though an admin moved it to somebody else ({@code admin/PowerMove}). */
    private final Map<UUID, ResourceLocation> moved = new HashMap<>();
    private boolean initialized;
    public static PowerOwnershipSavedData get(MinecraftServer server) {
        PowerOwnershipSavedData data = server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(PowerOwnershipSavedData::new, PowerOwnershipSavedData::load), NAME);
        data.initialize(server);
        return data;
    }
    public static PowerOwnershipSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        PowerOwnershipSavedData data = new PowerOwnershipSavedData();
        CompoundTag entries = tag.getCompound("owners");
        for (String key : entries.getAllKeys()) {
            ResourceLocation power = ResourceLocation.tryParse(key);
            if (power != null && entries.hasUUID(key)) data.owners.put(power, entries.getUUID(key));
        }
        CompoundTag shares = tag.getCompound("shared");
        for (String key : shares.getAllKeys()) {
            ResourceLocation power = ResourceLocation.tryParse(key);
            if (power == null) continue;
            for (var element : shares.getList(key, net.minecraft.nbt.Tag.TAG_INT_ARRAY))
                data.shared.computeIfAbsent(power, p -> new LinkedHashSet<>()).add(net.minecraft.nbt.NbtUtils.loadUUID(element));
        }
        // (Saved before a share was handed on: whoever shares what nobody owns, owns it.)
        for (ResourceLocation power : List.copyOf(data.shared.keySet())) if (!data.owners.containsKey(power)) data.handOn(power);
        CompoundTag gone = tag.getCompound("moved");
        for (String key : gone.getAllKeys()) {
            ResourceLocation power = ResourceLocation.tryParse(gone.getString(key));
            try { if (power != null) data.moved.put(UUID.fromString(key), power); } catch (IllegalArgumentException ignored) { }
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag entries = new CompoundTag();
        owners.forEach((power, owner) -> entries.putUUID(power.toString(), owner));
        tag.put("owners", entries);
        CompoundTag shares = new CompoundTag();
        shared.forEach((power, holders) -> {
            if (holders.isEmpty()) return;
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            // (In the order they came to have it: the first is next in line to own it.)
            holders.forEach(holder -> list.add(net.minecraft.nbt.NbtUtils.createUUID(holder)));
            shares.put(power.toString(), list);
        });
        tag.put("shared", shares);
        CompoundTag gone = new CompoundTag();
        moved.forEach((player, power) -> gone.putString(player.toString(), power.toString()));
        tag.put("moved", gone);
        return tag;
    }

    /** Players the Formula or an admin gave {@code power} although someone else owns it, in the order they were. */
    public Set<UUID> sharers(ResourceLocation power) { return Collections.unmodifiableSet(new LinkedHashSet<>(shared.getOrDefault(power, Set.of()))); }
    public boolean shares(ResourceLocation power, UUID player) { return shared.getOrDefault(power, Set.of()).contains(player); }
    /** Records {@code player} as holding {@code power} beside its owner (the Formula's shared awakening, or an admin's). */
    public void share(ResourceLocation power, UUID player) {
        if (player.equals(owners.get(power))) return;
        if (shared.computeIfAbsent(power, p -> new LinkedHashSet<>()).add(player)) setDirty();
    }
    /** {@code player} no longer holds {@code power} as a share. */
    public void unshare(ResourceLocation power, UUID player) {
        Set<UUID> holders = shared.get(power);
        if (holders != null && holders.remove(player)) {
            if (holders.isEmpty()) shared.remove(power);
            setDirty();
        }
    }
    /** Every share {@code player} holds dropped (tests, and a share turned into ownership). */
    public void unshareAll(UUID player) { for (ResourceLocation power : List.copyOf(shared.keySet())) unshare(power, player); }
    public Optional<UUID> owner(ResourceLocation power) { return Optional.ofNullable(owners.get(power)); }
    /** True while no power in this world has ever had an owner. */
    public boolean noneClaimed() { return owners.isEmpty(); }
    public boolean available(ResourceLocation power, UUID player) { return !owners.containsKey(power) || owners.get(power).equals(player); }
    /** {@code power}'s owner has it no more: it is free, or whoever shared it with them owns it. */
    public void release(ResourceLocation power) { if (owners.remove(power) != null) { handOn(power); setDirty(); } }
    /** Whoever has shared {@code power} longest owns it now, if anyone does. */
    private void handOn(ResourceLocation power) {
        Set<UUID> holders = shared.get(power);
        if (holders == null || holders.isEmpty()) return;
        UUID next = holders.iterator().next();
        unshare(power, next);
        owners.put(power, next);
        setDirty();
    }

    /** {@code power} is somebody else's now, though it still sits in {@code player}'s saved file: they lose it as they join. */
    public void moved(UUID player, ResourceLocation power) { moved.put(player, power); setDirty(); }
    /** What {@code player} is to lose as they join, asked once: it is forgotten here. */
    public Optional<ResourceLocation> takeMoved(UUID player) {
        ResourceLocation power = moved.remove(player);
        if (power != null) setDirty();
        return Optional.ofNullable(power);
    }
    /**
     * Whether {@code power} is only still written in the saved file of {@code player}, who isn't here: the console gave it to
     * somebody else since, and it leaves them as they join. Whoever reads a saved file for a power asks this.
     */
    public static boolean gone(MinecraftServer server, UUID player, ResourceLocation power) {
        return power.equals(get(server).moved.get(player)) || com.jayptucker.heroesevolved.newpower.Sleepers.gone(server, player, power)
                || com.jayptucker.heroesevolved.worldwalking.Bearer.gone(server, player, power);
    }
    /**
     * Frees every power {@code player} has a claim on that {@code keep} doesn't keep (the ones they no longer hold), so
     * each can be given out again. Returns how many were freed.
     */
    public int releaseFor(UUID player, java.util.function.Predicate<ResourceLocation> keep) {
        int freed = 0;
        for (var entry : List.copyOf(owners.entrySet()))
            if (entry.getValue().equals(player) && !keep.test(entry.getKey())) {
                release(entry.getKey());
                freed++;
            }
        if (freed > 0) setDirty();
        return freed;
    }
    public boolean claim(ResourceLocation power, UUID player) {
        if (!available(power, player)) return false;
        if (owners.putIfAbsent(power, player) == null) setDirty();
        // A sharer whose owner let the power go now owns it outright.
        unshare(power, player);
        return true;
    }
    /**
     * For admins: frees the claim on {@code power} when its recorded owner no longer holds it (an admin removed or replaced
     * it, or it was a dormant power since cleared). Returns true when {@code player} may now take it.
     */
    public boolean reclaimForAdmin(MinecraftServer server, ResourceLocation power, UUID player) {
        // (Each time it is let go, the next who shares it owns it, until nobody does.)
        for (UUID owner = owners.get(power); owner != null && !owner.equals(player); owner = owners.get(power)) {
            if (holds(server, owner, power)) return false;
            release(power);
        }
        return true;
    }

    /** Whether {@code player} still has {@code power} assigned: live data when online, their saved file when offline. */
    public static boolean holds(MinecraftServer server, UUID player, ResourceLocation power) {
        net.minecraft.world.entity.player.Player online = server.getPlayerList().getPlayer(player);
        for (var level : server.getAllLevels()) if (online == null) online = level.getPlayerByUUID(player);
        if (online != null) return online.getData(ModDataAttachments.PLAYER_ABILITIES).hasAbility(power);
        if (gone(server, player, power)) return false;
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player + ".dat");
        if (!Files.isRegularFile(file)) return false;
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.create(16 * 1024 * 1024));
            return root.getCompound("neoforge:attachments").getCompound("heroesevolved:player_abilities")
                    .getCompound("abilities").contains(power.toString());
        } catch (Exception e) {
            // Unreadable: keep the claim rather than hand someone's power away by mistake.
            HeroesEvolved.LOGGER.warn("Could not read {} to check power ownership", file.getFileName(), e);
            return true;
        }
    }

    public void importLegacyPlayer(UUID player, CompoundTag root) {
        CompoundTag powers = root.getCompound("neoforge:attachments")
                .getCompound("heroesevolved:player_abilities").getCompound("abilities");
        for (String key : powers.getAllKeys()) {
            ResourceLocation power = ResourceLocation.tryParse(key);
            if (power != null && AbilityRegistry.ABILITIES.containsKey(power) && !power.equals(moved.get(player))) claim(power, player);
        }
    }
    private void initialize(MinecraftServer server) {
        if (initialized) return;
        initialized = true;
        Path directory = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        if (Files.isDirectory(directory)) try (var paths = Files.list(directory)) {
            for (Path path : paths.filter(p -> p.getFileName().toString().endsWith(".dat"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString())).toList()) {
                try {
                    String file = path.getFileName().toString();
                    UUID player = UUID.fromString(file.substring(0, file.length() - 4));
                    CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.create(16 * 1024 * 1024));
                    importLegacyPlayer(player, root);
                } catch (Exception e) { HeroesEvolved.LOGGER.warn("Could not migrate power ownership from {}", path.getFileName(), e); }
            }
        } catch (Exception e) { HeroesEvolved.LOGGER.error("Could not scan existing player power ownership", e); }
        for (var player : server.getPlayerList().getPlayers())
            player.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().ifPresent(entry -> claim(entry.getKey(), player.getUUID()));
    }
}
