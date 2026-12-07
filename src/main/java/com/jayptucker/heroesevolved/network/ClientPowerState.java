package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerResources;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** The local player's powers as last sent by the server (client only). */
public final class ClientPowerState {
    private static volatile PlayerPowerSyncPayload latestSnapshot =
        new PlayerPowerSyncPayload(0, 0, 0, List.of(), List.of());

    private ClientPowerState() {
    }

    public static PlayerPowerSyncPayload getSnapshot() {
        return latestSnapshot;
    }

    public static void update(PlayerPowerSyncPayload snapshot) {
        latestSnapshot = snapshot;
    }

    /**
     * Whether the local player can use {@code resource}, by the server's own rule ({@link PowerResources#usable}): their
     * own power, or a set they carry as an empath ({@link ClientMimicMemory}). Every ring at the top left asks this.
     */
    public static boolean holds(PowerResources.Resource resource) {
        return PowerResources.usable(resource, owned(), carried());
    }

    /** The local player's own awakened powers. */
    public static Set<ResourceLocation> owned() {
        return latestSnapshot.abilities().stream().filter(a -> a.unlocked()).map(a -> a.abilityId()).collect(Collectors.toSet());
    }

    /** The powers an empath carries sets of (near and kept), as the memory wheel shows them, or the one an absorber holds. */
    public static Set<ResourceLocation> carried() {
        Set<ResourceLocation> carried = ClientMimicMemory.get().slots().stream()
                .map(slot -> ResourceLocation.tryBuild(HeroesEvolved.MOD_ID, slot.power()))
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        ResourceLocation held = ClientAbsorption.power().isEmpty() ? null : ResourceLocation.tryBuild(HeroesEvolved.MOD_ID, ClientAbsorption.power());
        if (held != null) carried.add(held);
        return carried;
    }

    /** The local player's Power Level as the snapshot gives it (their own power's entry), at least 1. */
    public static int level() {
        return latestSnapshot.abilities().stream().filter(a -> a.unlocked()).mapToInt(a -> a.level()).max().orElse(1);
    }
}
